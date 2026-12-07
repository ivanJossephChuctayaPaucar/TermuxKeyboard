package juloo.keyboard2.termux;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class SpokenPunctuationTest
{
  @Test
  public void spanish_flags()
  {
    assertEquals("ls -la", SpokenPunctuation.apply("ls guion la", "es-ES"));
    assertEquals("git commit -m hola",
        SpokenPunctuation.apply("git commit menos m hola", "es"));
    assertEquals("sudo apt install -y",
        SpokenPunctuation.apply("sudo apt install guion y", "es-ES"));
  }

  @Test
  public void spanish_paths()
  {
    assertEquals("./script.sh",
        SpokenPunctuation.apply("punto barra script punto sh", "es"));
    assertEquals("cat archivo.txt",
        SpokenPunctuation.apply("cat archivo punto txt", "es"));
    assertEquals("echo hola/mundo",
        SpokenPunctuation.apply("echo hola barra mundo", "es"));
    assertEquals("foo_bar",
        SpokenPunctuation.apply("foo guion bajo bar", "es"));
  }

  @Test
  public void accents_are_ignored()
  {
    assertEquals("ls -la", SpokenPunctuation.apply("ls guión la", "es"));
    assertEquals("ls -la", SpokenPunctuation.apply("ls guion la", "es-MX"));
  }

  @Test
  public void redirections_keep_spaces()
  {
    assertEquals("echo hola > archivo",
        SpokenPunctuation.apply("echo hola mayor que archivo", "es"));
    assertEquals("ls | grep txt",
        SpokenPunctuation.apply("ls tuberia grep txt", "es"));
  }

  @Test
  public void english_rules()
  {
    assertEquals("ls -la", SpokenPunctuation.apply("ls dash la", "en-US"));
    assertEquals("./script.sh",
        SpokenPunctuation.apply("dot slash script dot sh", "en"));
    assertEquals("cat file.txt",
        SpokenPunctuation.apply("cat file dot txt", "en"));
  }

  @Test
  public void unknown_language_is_unchanged()
  {
    assertEquals("ls guion la", SpokenPunctuation.apply("ls guion la", "de"));
    assertEquals("hola", SpokenPunctuation.apply("hola", null));
  }

  @Test
  public void punctuation_without_words()
  {
    assertEquals("-", SpokenPunctuation.apply("guion", "es"));
    assertEquals("--help", SpokenPunctuation.apply("doble guion help", "es"));
    assertEquals(";", SpokenPunctuation.apply("punto y coma", "es"));
  }
}
