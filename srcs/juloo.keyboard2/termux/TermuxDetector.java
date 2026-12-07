package juloo.keyboard2.termux;

import android.view.inputmethod.EditorInfo;

/** Detects the editors where the terminal command bar is useful. */
public final class TermuxDetector
{
  private TermuxDetector()
  {
  }

  /**
   * Termux and its debug variant. Other terminal emulators can be added here;
   * the command bar only needs {@code commitText()} and
   * {@code deleteSurroundingText()}, both supported by Termux.
   */
  public static boolean is_termux(EditorInfo info)
  {
    if (info == null || info.packageName == null)
      return false;
    String p = info.packageName;
    return p.equals("com.termux") || p.startsWith("com.termux.");
  }
}
