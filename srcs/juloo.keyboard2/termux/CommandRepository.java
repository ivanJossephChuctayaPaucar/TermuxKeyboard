package juloo.keyboard2.termux;

import android.content.Context;
import android.content.SharedPreferences;
import juloo.keyboard2.DirectBootAwarePreferences;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Loads the command list and remembers which commands the user accepts. */
public final class CommandRepository
{
  static final String ASSET = "commands.txt";
  static final String EXTRA_FILE = "commands.txt";
  static final String KEY_USAGE = "termux_command_usage";
  static final String KEY_USER_COMMANDS = "termux_user_commands";

  private final Context _context;
  private final SharedPreferences _prefs;
  private List<Command> _commands = null;
  private Map<String, Integer> _usage = null;

  public CommandRepository(Context context)
  {
    _context = context.getApplicationContext();
    _prefs = DirectBootAwarePreferences.get_shared_preferences(context);
  }

  public List<Command> commands()
  {
    if (_commands == null)
    {
      List<Command> all = new ArrayList<>();
      load_asset(all);
      load_extra_file(all);
      load_user_pref(all);
      _commands = Command.deduplicate(all);
    }
    return _commands;
  }

  public Map<String, Integer> usage()
  {
    if (_usage == null)
    {
      _usage = new HashMap<>();
      String raw = _prefs.getString(KEY_USAGE, "");
      if (raw != null && !raw.isEmpty())
      {
        for (String line : raw.split("\n"))
        {
          int tab = line.lastIndexOf('\t');
          if (tab <= 0)
            continue;
          try
          {
            _usage.put(line.substring(0, tab),
                Integer.parseInt(line.substring(tab + 1)));
          }
          catch (NumberFormatException _e) { /* ignore */ }
        }
      }
    }
    return _usage;
  }

  /** Remember that [name] was accepted, to rank it higher next time. */
  public void record_use(String name)
  {
    Map<String, Integer> usage = usage();
    Integer old = usage.get(name);
    usage.put(name, (old == null ? 1 : old + 1));
    StringBuilder b = new StringBuilder();
    for (Map.Entry<String, Integer> e : usage.entrySet())
    {
      if (b.length() > 0)
        b.append('\n');
      b.append(e.getKey()).append('\t').append(e.getValue());
    }
    _prefs.edit().putString(KEY_USAGE, b.toString()).apply();
  }

  void load_asset(List<Command> out)
  {
    try (BufferedReader r = new BufferedReader(new InputStreamReader(
            _context.getAssets().open(ASSET), "UTF-8")))
    {
      parse(r, out);
    }
    catch (Exception _e)
    {
      // The asset is bundled with the app; this should not happen.
    }
  }

  /**
   * Optional extra file in the app-specific external directory (for example
   * {@code Android/data/com.termuxkeyboard/files/commands.txt}). Users can push
   * it with adb or a file manager without rebuilding the app.
   */
  void load_extra_file(List<Command> out)
  {
    File dir = _context.getExternalFilesDir(null);
    if (dir == null)
      return;
    File f = new File(dir, EXTRA_FILE);
    if (!f.isFile())
      return;
    try (BufferedReader r = new BufferedReader(new FileReader(f)))
    {
      parse(r, out);
    }
    catch (Exception _e)
    {
      // Ignore unreadable extra files.
    }
  }

  /** Commands added from the settings screen, one per line. */
  void load_user_pref(List<Command> out)
  {
    String raw = _prefs.getString(KEY_USER_COMMANDS, "");
    if (raw == null || raw.isEmpty())
      return;
    for (String line : raw.split("\n"))
    {
      line = line.trim();
      if (line.isEmpty() || line.startsWith("#"))
        continue;
      int tab = line.indexOf('\t');
      if (tab < 0)
        tab = line.indexOf('|');
      if (tab < 0)
        out.add(new Command(line, ""));
      else
        out.add(new Command(line.substring(0, tab).trim(),
              line.substring(tab + 1).trim()));
    }
  }

  static void parse(BufferedReader r, List<Command> out) throws Exception
  {
    String line;
    while ((line = r.readLine()) != null)
    {
      line = line.trim();
      if (line.isEmpty() || line.startsWith("#"))
        continue;
      int tab = line.indexOf('\t');
      if (tab < 0)
        tab = line.indexOf('|');
      if (tab < 0)
        out.add(new Command(line, ""));
      else
        out.add(new Command(line.substring(0, tab).trim(),
              line.substring(tab + 1).trim()));
    }
  }
}
