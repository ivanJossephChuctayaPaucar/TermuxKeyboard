package juloo.keyboard2.termux;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Turns spoken punctuation into symbols so a command can be dictated, for
 * example "ls guion la" becomes {@code ls -la} and "punto barra script punto
 * sh" becomes {@code ./script.sh}.
 *
 * <p>This is terminal specific: it is only applied to dictation in terminal
 * mode, and it can be disabled in the settings.
 */
public final class SpokenPunctuation
{
  /** How the symbol is separated from the surrounding words. */
  enum Join
  {
    /** A space before, no space after: {@code -la}, {@code --help}. */
    PREFIX,
    /** No space before nor after: {@code foo/bar}, {@code a.b}. */
    INFIX,
    /** No space before, a space after: {@code foo;}. */
    SUFFIX,
    /** A space before and after: {@code foo | bar}. */
    FULL,
  }

  static final class Rule
  {
    final String[] words;
    final String symbol;
    final Join join;

    Rule(String symbol, Join join, String... words)
    {
      this.symbol = symbol;
      this.join = join;
      this.words = words;
    }
  }

  /** All rules by primary language subtag. */
  static final Map<String, List<Rule>> RULES = new HashMap<>();

  static
  {
    List<Rule> es = new ArrayList<>();
    add(es, ".", Join.INFIX, "punto");
    add(es, "./", Join.INFIX, "punto barra");
    add(es, ",", Join.SUFFIX, "coma");
    add(es, ";", Join.SUFFIX, "punto y coma");
    add(es, ":", Join.INFIX, "dos puntos");
    add(es, "-", Join.PREFIX, "guion");
    add(es, "-", Join.PREFIX, "guión");
    add(es, "-", Join.PREFIX, "menos");
    add(es, "--", Join.PREFIX, "doble guion");
    add(es, "--", Join.PREFIX, "doble guión");
    add(es, "_", Join.INFIX, "guion bajo");
    add(es, "_", Join.INFIX, "guión bajo");
    add(es, "_", Join.INFIX, "barra baja");
    add(es, "/", Join.INFIX, "barra");
    add(es, "\\", Join.INFIX, "barra invertida");
    add(es, "\\", Join.INFIX, "barra inversa");
    add(es, "~", Join.PREFIX, "tilde");
    add(es, "*", Join.INFIX, "asterisco");
    add(es, "#", Join.PREFIX, "almohadilla");
    add(es, "#", Join.PREFIX, "numeral");
    add(es, "$", Join.PREFIX, "dolar");
    add(es, "$", Join.PREFIX, "dólar");
    add(es, "%", Join.INFIX, "porcentaje");
    add(es, "&", Join.FULL, "ampersand");
    add(es, "&", Join.FULL, "y comercial");
    add(es, "=", Join.INFIX, "igual");
    add(es, "@", Join.PREFIX, "arroba");
    add(es, "^", Join.INFIX, "circunflejo");
    add(es, "|", Join.FULL, "tuberia");
    add(es, "|", Join.FULL, "tubería");
    add(es, ">", Join.FULL, "mayor que");
    add(es, "<", Join.FULL, "menor que");
    RULES.put("es", es);

    List<Rule> en = new ArrayList<>();
    add(en, ".", Join.INFIX, "period");
    add(en, ".", Join.INFIX, "dot");
    add(en, ".", Join.INFIX, "full stop");
    add(en, "./", Join.INFIX, "dot slash");
    add(en, ",", Join.SUFFIX, "comma");
    add(en, ";", Join.SUFFIX, "semicolon");
    add(en, ";", Join.SUFFIX, "semi colon");
    add(en, ":", Join.INFIX, "colon");
    add(en, "-", Join.PREFIX, "dash");
    add(en, "-", Join.PREFIX, "hyphen");
    add(en, "-", Join.PREFIX, "minus");
    add(en, "--", Join.PREFIX, "double dash");
    add(en, "--", Join.PREFIX, "double hyphen");
    add(en, "_", Join.INFIX, "underscore");
    add(en, "_", Join.INFIX, "under score");
    add(en, "/", Join.INFIX, "slash");
    add(en, "/", Join.INFIX, "forward slash");
    add(en, "\\", Join.INFIX, "backslash");
    add(en, "\\", Join.INFIX, "back slash");
    add(en, "~", Join.PREFIX, "tilde");
    add(en, "*", Join.INFIX, "asterisk");
    add(en, "*", Join.INFIX, "star");
    add(en, "#", Join.PREFIX, "hash");
    add(en, "#", Join.PREFIX, "pound");
    add(en, "$", Join.PREFIX, "dollar");
    add(en, "$", Join.PREFIX, "dollar sign");
    add(en, "%", Join.INFIX, "percent");
    add(en, "&", Join.FULL, "ampersand");
    add(en, "=", Join.INFIX, "equals");
    add(en, "=", Join.INFIX, "equal sign");
    add(en, "@", Join.PREFIX, "at sign");
    add(en, "^", Join.INFIX, "caret");
    add(en, "|", Join.FULL, "pipe");
    add(en, ">", Join.FULL, "greater than");
    add(en, "<", Join.FULL, "less than");
    RULES.put("en", en);
  }

  static void add(List<Rule> rules, String symbol, Join join, String words)
  {
    rules.add(new Rule(symbol, join, words.split(" ")));
  }

  private SpokenPunctuation()
  {
  }

  /**
   * Apply the rules of [lang_tag] to [text]. Unknown languages and text
   * without rules are returned unchanged.
   */
  public static String apply(String text, String lang_tag)
  {
    if (text == null || text.isEmpty())
      return text;
    List<Rule> rules = rules_for(lang_tag);
    if (rules.isEmpty())
      return text;
    String[] words = text.trim().split("\\s+");
    StringBuilder out = new StringBuilder();
    boolean glue_next = false;
    int i = 0;
    while (i < words.length)
    {
      Rule rule = match(rules, words, i);
      if (rule != null)
      {
        append_symbol(out, rule.symbol, rule.join, glue_next);
        glue_next = rule.join != Join.SUFFIX;
        i += rule.words.length;
        continue;
      }
      if (out.length() > 0 && !glue_next)
        out.append(' ');
      out.append(words[i]);
      glue_next = false;
      i++;
    }
    return out.toString();
  }

  static void append_symbol(StringBuilder out, String symbol, Join join,
      boolean glue)
  {
    switch (join)
    {
      case PREFIX:
        if (out.length() > 0 && !glue)
          out.append(' ');
        out.append(symbol);
        break;
      case INFIX:
        out.append(symbol);
        break;
      case SUFFIX:
        out.append(symbol);
        break;
      case FULL:
        if (out.length() > 0 && !glue)
          out.append(' ');
        out.append(symbol);
        out.append(' ');
        break;
    }
  }

  /** Try to match the longest rule starting at [index]. */
  static Rule match(List<Rule> rules, String[] words, int index)
  {
    Rule best = null;
    for (Rule r : rules)
    {
      if (index + r.words.length > words.length || r.words.length == 0)
        continue;
      boolean ok = true;
      for (int j = 0; j < r.words.length; j++)
      {
        if (!normalize(words[index + j]).equals(r.words[j]))
        {
          ok = false;
          break;
        }
      }
      if (ok && (best == null || r.words.length > best.words.length))
        best = r;
    }
    return best;
  }

  static List<Rule> rules_for(String lang_tag)
  {
    if (lang_tag == null)
      return new ArrayList<>();
    String lang = lang_tag.toLowerCase(Locale.ROOT);
    int sep = lang.indexOf('-');
    if (sep < 0)
      sep = lang.indexOf('_');
    if (sep > 0)
      lang = lang.substring(0, sep);
    List<Rule> rules = RULES.get(lang);
    return rules == null ? new ArrayList<Rule>() : rules;
  }

  /** Lowercase and remove accents so "guión" matches "guion". */
  static String normalize(String word)
  {
    String n = Normalizer.normalize(word, Normalizer.Form.NFD);
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < n.length(); i++)
    {
      char c = n.charAt(i);
      if (Character.getType(c) != Character.NON_SPACING_MARK)
        b.append(Character.toLowerCase(c));
    }
    return b.toString();
  }
}
