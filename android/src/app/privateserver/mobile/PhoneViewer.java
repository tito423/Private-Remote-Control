package app.privateserver.mobile;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;

final class PhoneViewer {
    static final String DEVICE = "phone-relay-device";
    static final String NAME = "phone-relay-name";
    static final String VIEW_ONLY = "phone-relay-view-only";

    private PhoneViewer() {}

    static void showDevices(Activity activity, String address, JSONArray devices) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        AlertDialog.Builder dialog = new AlertDialog.Builder(activity).setTitle(R.string.phone_devices)
            .setNegativeButton(R.string.cancel, null);
        if (devices.length() == 0) {
            dialog.setMessage(R.string.phone_devices_empty).show();
            return;
        }
        String[] names = new String[devices.length()];
        for (int index = 0; index < devices.length(); index++) {
            JSONObject device = devices.optJSONObject(index);
            String name = device.optString("name");
            names[index] = device.optBoolean("busy") ? activity.getString(R.string.phone_device_busy, name) : name;
        }
        dialog.setItems(names, (selection, index) -> {
            JSONObject device = devices.optJSONObject(index);
            if (device.optBoolean("busy")) {
                Toast.makeText(activity, names[index], Toast.LENGTH_SHORT).show();
                return;
            }
            activity.startActivity(new Intent(activity, DesktopActivity.class)
                .putExtra(PhoneRelayClient.ADDRESS, address)
                .putExtra(DEVICE, device.optString("id"))
                .putExtra(NAME, device.optString("name"))
                .putExtra(VIEW_ONLY, device.optBoolean("viewOnly", true)));
        }).show();
    }

    static Bitmap decode(byte[] jpeg, int length) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(jpeg, 0, length, bounds);
        if (!"image/jpeg".equals(bounds.outMimeType) || bounds.outWidth < 1 || bounds.outHeight < 1 ||
                bounds.outWidth > PhoneHostFrames.MAX_EDGE || bounds.outHeight > PhoneHostFrames.MAX_EDGE) {
            throw new AppError(R.string.invalid_screen_frame);
        }
        return BitmapFactory.decodeByteArray(jpeg, 0, length);
    }
}
