package juloo.keyboard2.termux;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** One command known to the command bar. */
public final class Command
{
  public final String name;
  public final String description;

  public Command(String name, String description)
  {
    this.name = name;
    this.description = description == null ? "" : description;
  }

  @Override
  public String toString()
  {
    return name;
  }

  /**
   * Pick the commands to show for [prefix].
   *
   * <p>Only commands starting with [prefix] are suggested, except when there is
   * exactly one command at edit distance one: that single fuzzy candidate is
   * useful to recover from a typo. Paths and flags are never completed.
   *
   * <p>[usage] maps command names to how many times the user accepted them and
   * is used to rank the results; commands with the same score keep the order
   * of [all].
   */
  public static List<Command> suggest(List<Command> all, String prefix,
      Map<String, Integer> usage, int limit)
  {
    List<Command> out = new ArrayList<>();
    if (limit <= 0 || prefix == null)
      return out;
    if (prefix.startsWith("/") || prefix.startsWith(".") || prefix.startsWith("~")
        || prefix.startsWith("$") || prefix.indexOf('/') >= 0)
      return out;

    List<Command> prefix_matches = new ArrayList<>();
    for (Command c : all)
    {
      if (c.name.startsWith(prefix))
        prefix_matches.add(c);
    }

    if (!prefix_matches.isEmpty())
    {
      // Stable sort by usage, keeping the list order for equal scores.
      final Map<String, Integer> u = usage;
      Collections.sort(prefix_matches, new Comparator<Command>()
      {
        public int compare(Command a, Command b)
        {
          return Integer.compare(usage_of(u, b.name), usage_of(u, a.name));
        }
      });
      // Don't show a command whose name is already exactly typed, unless
      // there are other matches the user may want to see.
      out.addAll(prefix_matches);
    }
    else if (prefix.length() >= 2)
    {
      Command fuzzy = null;
      int count = 0;
      for (Command c : all)
      {
        if (is_distance_one(prefix, c.name))
        {
          fuzzy = c;
          count++;
        }
      }
      if (count == 1)
        out.add(fuzzy);
    }

    if (out.size() > limit)
      out = new ArrayList<>(out.subList(0, limit));
    return out;
  }

  static int usage_of(Map<String, Integer> usage, String name)
  {
    if (usage == null)
      return 0;
    Integer n = usage.get(name);
    return n == null ? 0 : n;
  }

  /** Whether [a] and [b] differ by exactly one insertion, deletion or
      substitution. */
  public static boolean is_distance_one(String a, String b)
  {
    int la = a.length();
    int lb = b.length();
    if (Math.abs(la - lb) > 1)
      return false;
    if (la == lb)
    {
      int diffs = 0;
      for (int i = 0; i < la; i++)
      {
        if (a.charAt(i) != b.charAt(i) && ++diffs > 1)
          return false;
      }
      return diffs == 1;
    }
    String longer = la > lb ? a : b;
    String shorter = la > lb ? b : a;
    int i = 0;
    while (i < shorter.length() && longer.charAt(i) == shorter.charAt(i))
      i++;
    // Skip the extra char of the longer string.
    return longer.substring(i + 1).equals(shorter.substring(i));
  }

  /** Deduplicate a command list by name, keeping the first occurrence. */
  public static List<Command> deduplicate(List<Command> commands)
  {
    HashSet<String> seen = new HashSet<>();
    List<Command> out = new ArrayList<>();
    for (Command c : commands)
    {
      if (c != null && c.name != null && !c.name.isEmpty() && seen.add(c.name))
        out.add(c);
    }
    return out;
  }
}
