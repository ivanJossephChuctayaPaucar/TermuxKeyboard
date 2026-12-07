package juloo.keyboard2.termux;

/**
 * Local model of the line being typed in a terminal.
 *
 * <p>Termux implements the input connection with a {@code BaseInputConnection}
 * whose editable text is cleared after every {@code commitText()}. As a
 * consequence the IME cannot query the text before the cursor, which is
 * required to know whether the cursor is at a command position.
 *
 * <p>This class mirrors the edits that the keyboard sends to the terminal. It
 * is a best-effort model: when an edit cannot be tracked (for example a shell
 * completion triggered by Tab, or a key that has its own readline meaning),
 * {@link #invalidate()} is called and no suggestions are produced until the
 * next line is started.
 */
public final class CommandLine
{
  /** Characters that can appear in a command name. */
  static boolean is_token_char(char c)
  {
    return Character.isLetterOrDigit(c) || c == '_' || c == '-' || c == '+'
      || c == '.';
  }

  /** Characters that start a new command segment when they appear unquoted. */
  static boolean is_separator(char c)
  {
    switch (c)
    {
      case '|': case ';': case '&': case '(': case ')':
      case '`': case '{': case '}':
        return true;
      default:
        return false;
    }
  }

  /** Commands that can precede another command. */
  static boolean is_wrapper(String w)
  {
    switch (w)
    {
      case "sudo": case "doas": case "su": case "runuser": case "tsu":
      case "env": case "time": case "command": case "exec": case "builtin":
      case "nohup": case "busybox": case "xargs": case "nice": case "ionice":
      case "stdbuf": case "timeout": case "watch": case "strace":
      case "ltrace": case "valgrind": case "proxychains": case "proxychains4":
      case "pkexec": case "fakeroot": case "chroot":
        return true;
      default:
        return false;
    }
  }

  static boolean is_env_assignment(String w)
  {
    int eq = w.indexOf('=');
    if (eq <= 0)
      return false;
    if (!Character.isLetter(w.charAt(0)) && w.charAt(0) != '_')
      return false;
    for (int i = 1; i < eq; i++)
    {
      char c = w.charAt(i);
      if (!Character.isLetterOrDigit(c) && c != '_')
        return false;
    }
    return true;
  }

  /** A token around the cursor. */
  public static final class Token
  {
    /** Start offset in the line. */
    public final int start;
    /** End offset in the line. */
    public final int end;
    public final String text;
    /** Whether the token is in a position where a command name is expected. */
    public final boolean command_position;

    Token(int start, int end, String text, boolean command_position)
    {
      this.start = start;
      this.end = end;
      this.text = text;
      this.command_position = command_position;
    }

    public boolean looks_like_command_name()
    {
      if (!command_position || text.isEmpty())
        return command_position && text.isEmpty();
      char c = text.charAt(0);
      if (c == '.' || c == '/' || c == '~' || c == '$' || c == '-')
        return false;
      return text.indexOf('/') < 0;
    }
  }

  private final StringBuilder _line = new StringBuilder();
  private int _cursor;
  private boolean _valid = true;

  public String text()
  {
    return _line.toString();
  }

  public int cursor()
  {
    return _cursor;
  }

  public boolean is_valid()
  {
    return _valid;
  }

  /** Start a new line. */
  public void reset()
  {
    _line.setLength(0);
    _cursor = 0;
    _valid = true;
  }

  /**
   * Mark the model as unreliable. It stays unreliable until the next line is
   * started.
   */
  public void invalidate()
  {
    _valid = false;
  }

  /** Text was committed to the terminal. */
  public void typed(CharSequence s)
  {
    if (!_valid)
      return;
    String text = s.toString();
    // Pasting multi-line content starts a new line.
    int last_nl = Math.max(text.lastIndexOf('\n'), text.lastIndexOf('\r'));
    if (last_nl >= 0)
    {
      _line.setLength(0);
      _cursor = 0;
      text = text.substring(last_nl + 1);
    }
    _line.insert(_cursor, text);
    _cursor += text.length();
  }

  public void backspace()
  {
    if (_valid && _cursor > 0)
      _line.deleteCharAt(--_cursor);
  }

  public void delete_at_cursor()
  {
    if (_valid && _cursor < _line.length())
      _line.deleteCharAt(_cursor);
  }

  /** Delete the word before the cursor, like Ctrl+W in a shell. */
  public void delete_word_before()
  {
    if (!_valid)
      return;
    int end = _cursor;
    while (end > 0 && Character.isWhitespace(_line.charAt(end - 1)))
      end--;
    while (end > 0 && !Character.isWhitespace(_line.charAt(end - 1)))
      end--;
    _line.delete(end, _cursor);
    _cursor = end;
  }

  /** Delete the word after the cursor. */
  public void delete_word_after()
  {
    if (!_valid)
      return;
    int end = _cursor;
    while (end < _line.length() && Character.isWhitespace(_line.charAt(end)))
      end++;
    while (end < _line.length() && !Character.isWhitespace(_line.charAt(end)))
      end++;
    _line.delete(_cursor, end);
  }

  public void delete_to_start()
  {
    if (!_valid)
      return;
    _line.delete(0, _cursor);
    _cursor = 0;
  }

  public void delete_to_end()
  {
    if (_valid)
      _line.delete(_cursor, _line.length());
  }

  public void move_cursor(int delta)
  {
    if (!_valid)
      return;
    _cursor = Math.max(0, Math.min(_line.length(), _cursor + delta));
  }

  /** Move the cursor by one word to the left (negative) or right. */
  public void move_word(int direction)
  {
    if (!_valid)
      return;
    if (direction < 0)
    {
      while (_cursor > 0 && Character.isWhitespace(_line.charAt(_cursor - 1)))
        _cursor--;
      while (_cursor > 0 && !Character.isWhitespace(_line.charAt(_cursor - 1)))
        _cursor--;
    }
    else
    {
      while (_cursor < _line.length()
          && !Character.isWhitespace(_line.charAt(_cursor)))
        _cursor++;
      while (_cursor < _line.length()
          && Character.isWhitespace(_line.charAt(_cursor)))
        _cursor++;
    }
  }

  public void move_to_start()
  {
    if (_valid)
      _cursor = 0;
  }

  public void move_to_end()
  {
    if (_valid)
      _cursor = _line.length();
  }

  public void newline()
  {
    reset();
  }

  /** Replace the token under the cursor. Used to accept a suggestion. */
  public void replace_token(String text)
  {
    if (!_valid)
      return;
    Token t = token_at_cursor();
    if (t == null)
      return;
    _line.replace(t.start, t.end, text);
    _cursor = t.start + text.length();
  }

  /**
   * The token under the cursor, or {@code null} when the model is not
   * reliable.
   */
  public Token token_at_cursor()
  {
    if (!_valid)
      return null;
    int start = _cursor;
    while (start > 0 && is_token_char(_line.charAt(start - 1)))
      start--;
    int end = _cursor;
    while (end < _line.length() && is_token_char(_line.charAt(end)))
      end++;
    return new Token(start, end, _line.substring(start, end),
        is_command_position(start));
  }

  /**
   * The token under the cursor if a command name can be suggested there, or
   * {@code null}.
   */
  public Token command_token()
  {
    Token t = token_at_cursor();
    if (t == null || !t.looks_like_command_name())
      return null;
    return t;
  }

  /**
   * Whether a command name can appear at [pos]: the text since the last
   * command separator must be empty or only contain command wrappers, flags,
   * numeric arguments and environment assignments.
   */
  boolean is_command_position(int pos)
  {
    int start = pos;
    while (start > 0 && !is_separator(_line.charAt(start - 1)))
      start--;
    String prefix = _line.substring(start, pos).trim();
    if (prefix.isEmpty())
      return true;
    for (String w : prefix.split("\\s+"))
    {
      if (is_wrapper(w) || is_env_assignment(w) || w.matches("[0-9]+")
          || w.matches("-.*"))
        continue;
      return false;
    }
    return true;
  }
}
