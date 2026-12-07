package juloo.keyboard2.suggestions;

/**
 * A source of candidates shown above the keyboard.
 *
 * <p>Word suggestions, terminal command suggestions and dictation previews all
 * implement this interface so the candidates view does not need to know where
 * the candidates come from.
 */
public interface CandidatesSource
{
  /** Number of visible candidates. */
  public int count();

  /** Candidate at [index], or {@code null}. */
  public String get(int index);

  /** Candidate shown in the emoji slot, or {@code null}. */
  public String emoji();

  /** Whether the source is showing a live dictation preview. */
  public default boolean is_dictation()
  {
    return false;
  }
}
