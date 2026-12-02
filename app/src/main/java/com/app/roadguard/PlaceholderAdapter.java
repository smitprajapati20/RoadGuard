package com.app.roadguard;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

/**
 * A dropdown list for a Spinner. The first item ("Select ...") is shown in a lighter color.
 * Use:  spinner.setAdapter(new PlaceholderAdapter(this, R.array.vehicle_types));
 */
public class PlaceholderAdapter extends ArrayAdapter<String> {

    public PlaceholderAdapter(Context context, int arrayRes) {
        super(context, R.layout.item_spinner, context.getResources().getStringArray(arrayRes));
    }

    // The selected item shown on the Spinner
    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        TextView text = (TextView) super.getView(position, convertView, parent);
        setColor(text, position);
        return text;
    }

    // The items shown when the list is opened
    @Override
    public View getDropDownView(int position, View convertView, ViewGroup parent) {
        TextView text = (TextView) super.getDropDownView(position, convertView, parent);
        setColor(text, position);
        return text;
    }

    private void setColor(TextView text, int position) {
        if (position == 0) {
            text.setTextColor(ContextCompat.getColor(getContext(), R.color.hint_text));
        } else {
            text.setTextColor(ContextCompat.getColor(getContext(), R.color.primary_text));
        }
    }
}