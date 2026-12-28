package com.abdullahalmaksud.okkhor.test;

import android.app.Activity;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputConnectionWrapper;
import android.view.inputmethod.InputContentInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Button;
import java.io.IOException;

// Manual IME integration fixture. Installed only by installDebugAndroidTest.
public final class TestEditor extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        ImageView result = new ImageView(this);
        TextView requests = new TextView(this);
        int[] counts = new int[2];
        EditText rich = new EditText(this) {
            @Override public InputConnection onCreateInputConnection(EditorInfo info) {
                InputConnection ic = super.onCreateInputConnection(info);
                info.contentMimeTypes = new String[]{"image/*"};
                return new InputConnectionWrapper(ic, false) {
                    @Override public boolean commitContent(InputContentInfo content, int flags, Bundle opts) {
                        if (!content.getDescription().hasMimeType("image/png")) return false;
                        if (!"com.abdullahalmaksud.okkhor.stickers".equals(content.getContentUri().getAuthority())) return false;
                        content.requestPermission();
                        try (var input = getContentResolver().openInputStream(content.getContentUri())) {
                            var image = BitmapFactory.decodeStream(input);
                            if (image == null) return false;
                            result.setImageBitmap(image);
                            return true;
                        } catch (IOException | SecurityException failed) {
                            return false;
                        } finally {
                            content.releasePermission();
                        }
                    }
                };
            }
        };
        rich.setHint("Sticker + text");
        rich.setMinLines(2);
        page.addView(rich);
        EditText password = new EditText(this) {
            @Override public boolean onTextContextMenuItem(int id) {
                if (id == android.R.id.copy || id == android.R.id.paste) {
                    counts[id == android.R.id.copy ? 0 : 1]++;
                    // Count requests only. Never read password contents or override editor policy.
                    requests.setText("Password requests   Copy " + counts[0] + "   Paste " + counts[1]);
                }
                return super.onTextContextMenuItem(id);
            }
        };
        password.setHint("Password field test");
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password.setImportantForAutofill(EditText.IMPORTANT_FOR_AUTOFILL_NO);
        page.addView(password);
        page.addView(requests);
        Button sample = new Button(this);
        sample.setText("Select sample");
        sample.setOnClickListener(v -> {
            rich.requestFocus();
            rich.setText("Okkhor");
            rich.selectAll();
        });
        page.addView(sample);
        Button empty = new Button(this);
        empty.setText("Clear test text");
        empty.setOnClickListener(v -> {
            rich.requestFocus();
            rich.setText("");
        });
        page.addView(empty);
        page.addView(result);
        setContentView(page);
    }
}
