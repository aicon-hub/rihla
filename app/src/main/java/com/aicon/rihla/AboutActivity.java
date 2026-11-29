package com.aicon.rihla;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;

public class AboutActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle b) {
        UiStyle.apply(this);
        super.onCreate(b);
        setContentView(R.layout.activity_about);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        ((TextView) findViewById(R.id.version)).setText("v" + BuildConfig.VERSION_NAME + " · by AiCoN");
        ((TextView) findViewById(R.id.about_text)).setText(
                "Rihla tracks travel expenses on your trips and splits them fairly among friends. Travel only, on purpose.\n\n" +
                "• Trips with destination and dates, travel categories (transport, stay, food, fuel, tickets, activities).\n" +
                "• Everything stays on your device. No account, no server, no ads, no trackers.\n" +
                "• Split equally, by exact amounts, or by shares.\n" +
                "• Settle up with the fewest payments.\n" +
                "• Riba-free by design: no interest, no lending, nothing that conflicts with Islamic ethics.\n" +
                "• Free and open source under GPL-3.0.");
        TextView link = findViewById(R.id.link);
        link.setText("github.com/aicon-hub/rihla");
        link.setOnClickListener(v ->
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/aicon-hub/rihla"))));
    }
}
