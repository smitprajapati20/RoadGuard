package com.app.roadguard;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

/** Shows the list of garages / tow points. Each one can be opened in Maps or called. */
public class GarageList extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_garage_list);

        findViewById(R.id.txtBack).setOnClickListener(v -> finish());

        LinearLayout list = findViewById(R.id.garageList);

        // One card for every garage in Garages.LIST
        for (Garages.Garage garage : Garages.LIST) {
            View card = getLayoutInflater().inflate(R.layout.item_garage, list, false);

            ((TextView) card.findViewById(R.id.txtGarageName)).setText(garage.name);
            ((TextView) card.findViewById(R.id.txtGarageAddress)).setText(garage.address);
            ((TextView) card.findViewById(R.id.txtGaragePhone)).setText(garage.phone);

            card.findViewById(R.id.btnMap).setOnClickListener(v -> openInMaps(garage));
            card.findViewById(R.id.btnCall).setOnClickListener(v -> call(garage));

            list.addView(card);
        }
    }

    // Opens the garage's location in the Maps app (or in the browser if there is no Maps app)
    private void openInMaps(Garages.Garage garage) {
        Uri place = Uri.parse("geo:" + garage.lat + "," + garage.lng
                + "?q=" + garage.lat + "," + garage.lng + "(" + Uri.encode(garage.name) + ")");
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, place));
        } catch (ActivityNotFoundException e) {
            Uri web = Uri.parse("https://www.google.com/maps/search/?api=1&query=" + garage.lat + "," + garage.lng);
            startActivity(new Intent(Intent.ACTION_VIEW, web));
        }
    }

    // Opens the phone dialer with the number filled in (no permission needed)
    private void call(Garages.Garage garage) {
        startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + garage.phone)));
    }
}