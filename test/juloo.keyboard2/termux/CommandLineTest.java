package juloo.keyboard2.termux;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class CommandLineTest
{
  @Test
  public void first_word_is_a_command()
  {
    CommandLine l = new CommandLine();
    l.typed("ls");
    CommandLine.Token t = l.command_token();
    assertNotNull(t);
    assertEquals("ls", t.text);
    assertTrue(t.command_position);
  }

  @Test
  public void arguments_are_not_commands()
  {
    CommandLine l = new CommandLine();
    l.typed("ls -l /sdcard");
    assertNull(l.command_token());
  }

  @Test
  public void text_after_a_command_is_not_a_command()
  {
    CommandLine l = new CommandLine();
    l.typed("git ");
    CommandLine.Token t = l.token_at_cursor();
    assertNotNull(t);
    assertEquals("", t.text);
    assertFalse(t.command_position);
    assertNull(l.command_token());
  }

  @Test
  public void wrappers_keep_the_command_position()
  {
    CommandLine l = new CommandLine();
    l.typed("sudo apt");
    CommandLine.Token t = l.command_token();
    assertNotNull(t);
    assertEquals("apt", t.text);

    l.typed(" install");
    assertNull(l.command_token());

    CommandLine env = new CommandLine();
    env.typed("FOO=bar sudo -E ap");
    assertEquals("ap", env.command_token().text);
  }

  @Test
  public void pipes_and_semicolons_start_a_new_command()
  {
    CommandLine l = new CommandLine();
    l.typed("echo hi | gr");
    assertEquals("gr", l.command_token().text);

    l.typed("ep");
    assertEquals("grep", l.command_token().text);

    CommandLine s = new CommandLine();
    s.typed("cd /tmp && ls");
    assertEquals("ls", s.command_token().text);
  }

  @Test
  public void paths_are_not_completed()
  {
    CommandLine l = new CommandLine();
    l.typed("cd /us");
    assertNull(l.command_token());

    CommandLine d = new CommandLine();
    d.typed("./scr");
    assertNull(d.command_token());

    CommandLine h = new CommandLine();
    h.typed("cat ~/.ba");
    assertNull(h.command_token());
  }

  @Test
  public void command_names_can_contain_dashes_and_plus()
  {
    CommandLine l = new CommandLine();
    l.typed("termux-setup-storage");
    assertEquals("termux-setup-storage", l.command_token().text);

    CommandLine p = new CommandLine();
    p.typed("g++");
    assertEquals("g++", p.command_token().text);
  }

  @Test
  public void editing_keeps_the_model_in_sync()
  {
    CommandLine l = new CommandLine();
    l.typed("lss");
    l.backspace();
    assertEquals("ls", l.command_token().text);

    l.newline();
    l.typed("pwd");
    assertEquals("pwd", l.command_token().text);

    l.typed(" -P");
    l.move_to_start();
    assertEquals(0, l.cursor());
    l.delete_to_end();
    assertEquals("", l.text());
  }

  @Test
  public void pasting_a_multiline_text_starts_a_new_line()
  {
    CommandLine l = new CommandLine();
    l.typed("echo one\necho two\nls");
    assertEquals("ls", l.text());
  }

  @Test
  public void invalidate_stops_suggestions_until_newline()
  {
    CommandLine l = new CommandLine();
    l.typed("l");
    assertNotNull(l.command_token());
    l.invalidate();
    assertNull(l.command_token());
    l.typed("s");
    assertNull(l.command_token());
    l.newline();
    l.typed("ls");
    assertNotNull(l.command_token());
  }

  @Test
  public void replace_token_replaces_the_whole_word()
  {
    CommandLine l = new CommandLine();
    l.typed("termux-setup");
    l.replace_token("termux-setup-storage ");
    assertEquals("termux-setup-storage ", l.text());
    assertEquals(l.text().length(), l.cursor());
  }
}
