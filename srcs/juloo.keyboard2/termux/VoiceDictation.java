package juloo.keyboard2.termux;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import androidx.core.content.ContextCompat;
import android.os.Build;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import java.util.ArrayList;

/**
 * In-process dictation based on {@link SpeechRecognizer}.
 *
 * <p>Uses the on-device recognizer when available (Android 12+) and asks the
 * system recognizer to prefer offline recognition otherwise. Keeping the
 * recognizer in the IME process avoids switching to another keyboard and makes
 * it possible to show partial results above the keyboard and to insert the
 * final text without autocorrection.
 */
public final class VoiceDictation implements RecognitionListener
{
  public interface Callback
  {
    void on_listening_changed(boolean listening);

    /** Best partial transcription, possibly empty. */
    void on_partial(String text);

    /** Final transcription. */
    void on_result(String text);

    /** Human readable error, already localized. */
    void on_error(String message);

    /** RECORD_AUDIO is not granted. */
    void on_permission_needed();
  }

  private final Context _context;
  private final Callback _callback;
  private SpeechRecognizer _recognizer;
  private boolean _listening = false;
  private boolean _stopping = false;
  private String _last_partial = "";

  public VoiceDictation(Context context, Callback callback)
  {
    _context = context.getApplicationContext();
    _callback = callback;
  }

  public boolean is_listening()
  {
    return _listening;
  }

  public void start(String language_tag)
  {
    if (_listening)
      return;
    if (ContextCompat.checkSelfPermission(_context,
          Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
    {
      _callback.on_permission_needed();
      return;
    }
    boolean on_device = Build.VERSION.SDK_INT >= 31
      && SpeechRecognizer.isOnDeviceRecognitionAvailable(_context);
    try
    {
      _recognizer = on_device
        ? SpeechRecognizer.createOnDeviceSpeechRecognizer(_context)
        : SpeechRecognizer.createSpeechRecognizer(_context);
    }
    catch (Exception e)
    {
      _callback.on_error("No se pudo iniciar el reconocimiento de voz");
      return;
    }
    _recognizer.setRecognitionListener(this);

    Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
    intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
    intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
    intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
    // Never send audio to the network if an offline model is available.
    intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
    intent.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE,
        _context.getPackageName());
    if (language_tag != null && !language_tag.isEmpty())
      intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, language_tag);

    _listening = true;
    _stopping = false;
    _last_partial = "";
    _callback.on_listening_changed(true);
    try
    {
      _recognizer.startListening(intent);
    }
    catch (Exception e)
    {
      fail("No se pudo iniciar el reconocimiento de voz");
    }
  }

  /** Ask the recognizer to finish; the final result arrives asynchronously. */
  public void stop()
  {
    if (!_listening || _stopping)
      return;
    _stopping = true;
    if (_recognizer != null)
    {
      try
      {
        _recognizer.stopListening();
      }
      catch (Exception _e)
      {
        finish();
      }
    }
  }

  /** Abort without inserting anything. */
  public void cancel()
  {
    if (_recognizer != null)
    {
      try
      {
        _recognizer.cancel();
      }
      catch (Exception _e) { /* ignore */ }
    }
    finish();
  }

  public void destroy()
  {
    cancel();
    if (_recognizer != null)
    {
      _recognizer.destroy();
      _recognizer = null;
    }
  }

  void finish()
  {
    if (_recognizer != null)
    {
      _recognizer.destroy();
      _recognizer = null;
    }
    boolean was = _listening;
    _listening = false;
    _stopping = false;
    _last_partial = "";
    if (was)
      _callback.on_listening_changed(false);
  }

  void fail(String message)
  {
    finish();
    _callback.on_error(message);
  }

  String best(ArrayList<String> results)
  {
    if (results == null || results.isEmpty())
      return "";
    String s = results.get(0);
    return s == null ? "" : s.trim();
  }

  // RecognitionListener

  @Override
  public void onReadyForSpeech(Bundle params) { }

  @Override
  public void onBeginningOfSpeech() { }

  @Override
  public void onRmsChanged(float rmsdB) { }

  @Override
  public void onBufferReceived(byte[] buffer) { }

  @Override
  public void onEndOfSpeech()
  {
    _stopping = true;
  }

  @Override
  public void onError(int error)
  {
    switch (error)
    {
      case SpeechRecognizer.ERROR_NO_MATCH:
      case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
        // Some recognizers don't send a final result after stopListening().
        // Commit the last partial transcription in that case.
        if (_stopping && !_last_partial.isEmpty())
        {
          String text = _last_partial;
          finish();
          _callback.on_result(text);
        }
        else
        {
          finish();
        }
        return;
      case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
        finish();
        _callback.on_permission_needed();
        return;
      case SpeechRecognizer.ERROR_NETWORK:
      case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
        fail("Sin conexión y sin modelo de voz offline");
        return;
      case SpeechRecognizer.ERROR_AUDIO:
        fail("Error de micrófono");
        return;
      case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:
        fail("El reconocimiento de voz está ocupado");
        return;
      case SpeechRecognizer.ERROR_CLIENT:
        fail("El reconocimiento de voz se interrumpió");
        return;
      default:
        fail("No se pudo reconocer la voz (error " + error + ")");
        return;
    }
  }

  @Override
  public void onResults(Bundle results)
  {
    String text = best(results.getStringArrayList(
          SpeechRecognizer.RESULTS_RECOGNITION));
    finish();
    if (!text.isEmpty())
      _callback.on_result(text);
  }

  @Override
  public void onPartialResults(Bundle partialResults)
  {
    String text = best(partialResults.getStringArrayList(
          SpeechRecognizer.RESULTS_RECOGNITION));
    if (!text.isEmpty())
    {
      _last_partial = text;
      _callback.on_partial(text);
    }
  }

  @Override
  public void onEvent(int eventType, Bundle params) { }
}
