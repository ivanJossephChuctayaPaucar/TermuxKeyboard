package juloo.keyboard2.termux;

import android.content.Context;
import android.os.Handler;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import juloo.keyboard2.Config;
import juloo.keyboard2.suggestions.CandidatesSource;

/**
 * Terminal-specific behaviour: a local model of the current line, command
 * suggestions and terminal-aware dictation.
 *
 * <p>Only enabled when the connected editor is Termux. Dictation works in any
 * editor, but spoken punctuation and command suggestions are terminal only.
 */
public final class TerminalMode implements CandidatesSource
{
  public interface Host
  {
    /** Commit text as-is, without autocorrection. */
    void terminal_commit(String text);

    /** Delete [chars] characters before the cursor and commit [text]. */
    void terminal_replace_before(int chars, String text);

    /** Show the current candidates immediately. */
    void terminal_refresh_candidates();

    /** Open an activity that requests RECORD_AUDIO. */
    void terminal_request_mic_permission();

    Handler terminal_handler();
  }

  private final Host _host;
  private final Context _context;
  private final CommandRepository _repository;
  private final CommandLine _line = new CommandLine();
  private final VoiceDictation _voice;

  private boolean _active = false;
  private boolean _dictating = false;
  private boolean _terminal_punctuation = true;
  private String _partial = "";
  private String _language = "en";
  private List<Command> _matches = new ArrayList<>();
  private final Runnable _clear_partial = new Runnable()
  {
    public void run()
    {
      if (!_dictating)
        _partial = "";
    }
  };

  public TerminalMode(Context context, Host host)
  {
    _context = context.getApplicationContext();
    _host = host;
    _repository = new CommandRepository(context);
    _language = Locale.getDefault().toLanguageTag();
    _voice = new VoiceDictation(context, new VoiceDictation.Callback()
    {
      @Override
      public void on_listening_changed(boolean listening)
      {
        _dictating = listening;
        if (listening)
          _partial = "";
        else
          _host.terminal_handler().postDelayed(_clear_partial, 600);
        refresh();
      }

      @Override
      public void on_partial(String text)
      {
        _partial = text;
        refresh();
      }

      @Override
      public void on_result(String text)
      {
        _dictating = false;
        _partial = "";
        commit_dictation(text);
        refresh();
      }

      @Override
      public void on_error(String message)
      {
        _dictating = false;
        _partial = "";
        Toast.makeText(_context, message, Toast.LENGTH_SHORT).show();
        refresh();
      }

      @Override
      public void on_permission_needed()
      {
        _dictating = false;
        _partial = "";
        _host.terminal_request_mic_permission();
        refresh();
      }
    });
  }

  /** Called when a new editor is connected, before suggestions are computed. */
  public void start(EditorInfo info, Config config)
  {
    _active = config.terminal_mode_enabled && TermuxDetector.is_termux(info);
    _terminal_punctuation = config.dictation_terminal_punctuation;
    if (config.dictation_language != null && !config.dictation_language.isEmpty())
      _language = config.dictation_language;
    else if (config.device_locales != null
        && config.device_locales.default_ != null)
      _language = config.device_locales.default_.lang_tag;
    else
      _language = Locale.getDefault().toLanguageTag();
    _line.reset();
    _matches.clear();
    _partial = "";
    _voice.cancel();
    refresh();
  }

  public void destroy()
  {
    _voice.destroy();
  }

  public boolean is_active()
  {
    return _active;
  }

  public boolean is_dictating()
  {
    return _dictating;
  }

  /** Whether the candidates bar should be shown for this component. */
  public boolean should_show_candidates()
  {
    return _active || _dictating;
  }

  /** Text was committed to the editor. */
  public void on_typed(String text)
  {
    on_typed(text, 0);
  }

  /** Text was committed to the editor with the given meta state. */
  public void on_typed(String text, int meta)
  {
    if (!_active)
      return;
    // Unexpected Keyboard sends letters with [commitText] even when Ctrl or Alt
    // is held. Model the shortcuts we know and distrust the line otherwise.
    if ((meta & (KeyEvent.META_CTRL_ON | KeyEvent.META_ALT_ON)) != 0
        && text.length() == 1)
    {
      handle_ctrl_char(text.charAt(0));
      refresh();
      return;
    }
    _line.typed(text);
    refresh();
  }

  /** Handle a letter typed with Ctrl or Alt held. */
  void handle_ctrl_char(char c)
  {
    switch (Character.toLowerCase(c))
    {
      case 'a': _line.move_to_start(); break;
      case 'e': _line.move_to_end(); break;
      case 'u': _line.delete_to_start(); break;
      case 'k': _line.delete_to_end(); break;
      case 'w': _line.delete_word_before(); break;
      default: _line.invalidate(); break;
    }
  }

  /** The editor reports a new word; refresh the command suggestions. */
  public void on_word_changed()
  {
    if (_active)
      refresh();
  }

  public void refresh_suggestions()
  {
    if (_active)
      refresh();
  }

  /** A key event was sent to the editor. */
  public void on_key_event(int code, int meta)
  {
    if (!_active)
      return;
    boolean word = (meta & (KeyEvent.META_CTRL_ON | KeyEvent.META_ALT_ON)) != 0;
    switch (code)
    {
      case KeyEvent.KEYCODE_DEL:
        if (word)
          _line.delete_word_before();
        else
          _line.backspace();
        break;
      case KeyEvent.KEYCODE_FORWARD_DEL:
        if (word)
          _line.delete_word_after();
        else
          _line.delete_at_cursor();
        break;
      case KeyEvent.KEYCODE_ENTER:
      case KeyEvent.KEYCODE_NUMPAD_ENTER:
        _line.newline();
        break;
      case KeyEvent.KEYCODE_DPAD_LEFT:
        if (word)
          _line.move_word(-1);
        else
          _line.move_cursor(-1);
        break;
      case KeyEvent.KEYCODE_DPAD_RIGHT:
        if (word)
          _line.move_word(1);
        else
          _line.move_cursor(1);
        break;
      case KeyEvent.KEYCODE_MOVE_HOME:
        _line.move_to_start();
        break;
      case KeyEvent.KEYCODE_MOVE_END:
        _line.move_to_end();
        break;
      case KeyEvent.KEYCODE_CTRL_LEFT:
      case KeyEvent.KEYCODE_CTRL_RIGHT:
      case KeyEvent.KEYCODE_ALT_LEFT:
      case KeyEvent.KEYCODE_ALT_RIGHT:
      case KeyEvent.KEYCODE_SHIFT_LEFT:
      case KeyEvent.KEYCODE_SHIFT_RIGHT:
      case KeyEvent.KEYCODE_META_LEFT:
      case KeyEvent.KEYCODE_META_RIGHT:
      case KeyEvent.KEYCODE_CAPS_LOCK:
        return; // Modifiers don't change the line.
      case KeyEvent.KEYCODE_A:
        if (word)
        {
          _line.move_to_start();
          break;
        }
        _line.invalidate();
        break;
      case KeyEvent.KEYCODE_E:
        if (word)
        {
          _line.move_to_end();
          break;
        }
        _line.invalidate();
        break;
      case KeyEvent.KEYCODE_U:
        if (word)
        {
          _line.delete_to_start();
          break;
        }
        _line.invalidate();
        break;
      case KeyEvent.KEYCODE_K:
        if (word)
        {
          _line.delete_to_end();
          break;
        }
        _line.invalidate();
        break;
      case KeyEvent.KEYCODE_W:
        if (word)
        {
          _line.delete_word_before();
          break;
        }
        _line.invalidate();
        break;
      case KeyEvent.KEYCODE_TAB:
        // Shell completion rewrites the line behind our back.
      case KeyEvent.KEYCODE_ESCAPE:
      case KeyEvent.KEYCODE_DPAD_UP:
      case KeyEvent.KEYCODE_DPAD_DOWN:
      case KeyEvent.KEYCODE_PAGE_UP:
      case KeyEvent.KEYCODE_PAGE_DOWN:
        _line.invalidate();
        break;
      default:
        // A Ctrl shortcut we don't model (Ctrl+R, Ctrl+L, ...) may change the
        // line, so stop suggesting until the next prompt.
        if ((meta & KeyEvent.META_CTRL_ON) != 0)
          _line.invalidate();
        break;
    }
    refresh();
  }

  /** Delete [count] characters before the cursor in the local model. */
  public void on_deleted_before(int count)
  {
    if (!_active)
      return;
    for (int i = 0; i < count; i++)
      _line.backspace();
  }

  /** A candidate was tapped. */
  public void on_candidate_clicked(String candidate)
  {
    if (_dictating)
    {
      // Stop; the final result is committed by on_result().
      _voice.stop();
      return;
    }
    accept(candidate);
  }

  void accept(String command)
  {
    if (command == null || command.isEmpty())
      return;
    if (!_active)
    {
      _host.terminal_commit(command);
      return;
    }
    CommandLine.Token token = _line.command_token();
    String replacement = command + " ";
    if (token != null && _line.cursor() == token.end && token.text.length() > 0)
      _host.terminal_replace_before(token.text.length(), replacement);
    else
      _host.terminal_commit(replacement);
    _repository.record_use(command);
    refresh();
  }

  /** Start or stop dictation. */
  public void toggle_dictation()
  {
    if (_dictating)
    {
      _voice.stop();
      return;
    }
    _partial = "";
    _voice.start(_language);
    refresh();
  }

  public void cancel_dictation()
  {
    _voice.cancel();
  }

  void commit_dictation(String text)
  {
    String out = text == null ? "" : text.trim();
    if (out.isEmpty())
      return;
    if (_active && _terminal_punctuation)
      out = SpokenPunctuation.apply(out, _language);
    _host.terminal_commit(out);
    refresh();
  }

  void refresh()
  {
    if (_active && !_dictating)
    {
      CommandLine.Token token = _line.command_token();
      if (token == null)
        _matches.clear();
      else
        _matches = Command.suggest(_repository.commands(), token.text,
            _repository.usage(), 3);
    }
    else
    {
      _matches.clear();
    }
    _host.terminal_refresh_candidates();
  }

  // CandidatesSource

  @Override
  public int count()
  {
    if (_dictating)
      return 1;
    return _matches.size();
  }

  @Override
  public String get(int index)
  {
    if (_dictating)
    {
      if (index != 0)
        return null;
      return _partial.isEmpty() ? "🎙 Escuchando…" : _partial;
    }
    return index >= 0 && index < _matches.size()
      ? _matches.get(index).name : null;
  }

  @Override
  public String emoji()
  {
    return _dictating ? "■" : null;
  }

  @Override
  public boolean is_dictation()
  {
    return _dictating;
  }
}
