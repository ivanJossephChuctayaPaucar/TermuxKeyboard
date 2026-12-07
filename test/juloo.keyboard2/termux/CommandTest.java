package juloo.keyboard2.termux;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class CommandTest
{
  static List<Command> list(String... names)
  {
    List<Command> out = new ArrayList<>();
    for (String n : names)
      out.add(new Command(n, ""));
    return out;
  }

  @Test
  public void prefix_matches_keep_the_list_order()
  {
    List<Command> all = list("ls", "less", "ln", "cat");
    List<Command> r = Command.suggest(all, "l", null, 3);
    assertEquals(3, r.size());
    assertEquals("ls", r.get(0).name);
    assertEquals("less", r.get(1).name);
    assertEquals("ln", r.get(2).name);
  }

  @Test
  public void accepted_commands_are_ranked_higher()
  {
    List<Command> all = list("ls", "less", "ln");
    Map<String, Integer> usage = new HashMap<>();
    usage.put("ln", 5);
    List<Command> r = Command.suggest(all, "l", usage, 3);
    assertEquals("ln", r.get(0).name);
  }

  @Test
  public void a_unique_distance_one_candidate_is_suggested()
  {
    List<Command> all = list("python", "pip");
    List<Command> r = Command.suggest(all, "pyton", null, 3);
    assertEquals(1, r.size());
    assertEquals("python", r.get(0).name);
  }

  @Test
  public void ambiguous_fuzzy_matches_are_not_suggested()
  {
    List<Command> all = list("cat", "cut", "cot");
    assertTrue(Command.suggest(all, "cit", null, 3).isEmpty());
  }

  @Test
  public void exact_match_is_still_suggested()
  {
    List<Command> all = list("git", "git-lfs");
    List<Command> r = Command.suggest(all, "git", null, 3);
    assertEquals(2, r.size());
    assertEquals("git", r.get(0).name);
  }

  @Test
  public void paths_and_flags_are_not_completed()
  {
    List<Command> all = list("ls", "cat");
    assertTrue(Command.suggest(all, "/us", null, 3).isEmpty());
    assertTrue(Command.suggest(all, "-l", null, 3).isEmpty());
    assertTrue(Command.suggest(all, "dir/fi", null, 3).isEmpty());
  }

  @Test
  public void empty_prefix_returns_the_top_commands()
  {
    List<Command> all = list("ls", "cd", "pwd");
    Map<String, Integer> usage = new HashMap<>();
    usage.put("pwd", 10);
    List<Command> r = Command.suggest(all, "", usage, 2);
    assertEquals(2, r.size());
    assertEquals("pwd", r.get(0).name);
  }

  @Test
  public void distance_one()
  {
    assertTrue(Command.is_distance_one("ls", "lss"));
    assertTrue(Command.is_distance_one("ls", "l"));
    assertTrue(Command.is_distance_one("cat", "cut"));
    assertTrue(Command.is_distance_one("cat", "cats"));
    assertTrue(Command.is_distance_one("cat", "ct"));
    assertTrue(!Command.is_distance_one("python", "pyhton"));
    assertTrue(!Command.is_distance_one("ls", "ls"));
    assertTrue(!Command.is_distance_one("cat", "dog"));
  }
}
