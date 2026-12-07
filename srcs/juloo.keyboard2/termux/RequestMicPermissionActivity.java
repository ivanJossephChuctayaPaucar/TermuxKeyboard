package juloo.keyboard2.termux;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Bundle;
import androidx.core.content.ContextCompat;
import android.widget.Toast;

/**
 * Tiny transparent activity used by the IME to request the microphone
 * permission. An input method service cannot request permissions itself.
 */
public final class RequestMicPermissionActivity extends Activity
{
  private static final int REQUEST = 1;

  @Override
  public void onCreate(Bundle state)
  {
    super.onCreate(state);
    if (ContextCompat.checkSelfPermission(this,
          Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    {
      Toast.makeText(this, "Micrófono ya autorizado", Toast.LENGTH_SHORT).show();
      finish();
      return;
    }
    requestPermissions(new String[] { Manifest.permission.RECORD_AUDIO }, REQUEST);
  }

  @Override
  public void onRequestPermissionsResult(int request, String[] permissions,
      int[] results)
  {
    super.onRequestPermissionsResult(request, permissions, results);
    boolean granted = results.length > 0
      && results[0] == PackageManager.PERMISSION_GRANTED;
    Toast.makeText(this,
        granted ? "Micrófono autorizado" : "Sin micrófono no se puede dictar",
        Toast.LENGTH_SHORT).show();
    finish();
  }
}
