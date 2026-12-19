package com.rama.quetzal_zero.adapters;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import com.rama.quetzal_zero.R;
import com.rama.quetzal_zero.managers.DeviceThemeManager;
import com.rama.quetzal_zero.managers.FontManager;
import com.rama.quetzal_zero.managers.MusicManager;
import com.rama.quetzal_zero.managers.ZoomManager;
import com.rama.quetzal_zero.objects.DeviceThemes;
import com.rama.quetzal_zero.objects.Track;

import java.util.ArrayList;
import java.util.List;

/** The music list of tui: filterable, with a keyboard highlight drawn inverted like the app list. */
public class TrackListAdapter extends BaseAdapter {
    public interface Listener {
        void onTrackClicked(int position);
    }

    public static final int NO_HIGHLIGHT = -1;

    private final Context context;
    private List<Track> library = new ArrayList<>();
    private List<Track> displayed = new ArrayList<>();
    private String query = "";
    private int highlighted = 0;
    private Listener listener;

    public TrackListAdapter(Context context) {
        this.context = context;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setLibrary(List<Track> tracks) {
        library = new ArrayList<>(tracks);
        refilter();
    }

    public String getQuery() {
        return query;
    }

    public boolean hasQuery() {
        return !query.trim().isEmpty();
    }

    public void setQuery(String text) {
        String next = text == null ? "" : text;
        if (next.equals(query)) return;
        query = next;
        highlighted = 0;
        refilter();
    }

    private void refilter() {
        String needle = Track.normalize(query.trim());
        if (needle.length() == 0) {
            displayed = new ArrayList<>(library);
        } else {
            List<Track> out = new ArrayList<>();
            for (Track t : library) {
                if (t.normalizedName.contains(needle)) out.add(t);
            }
            displayed = out;
        }
        if (displayed.isEmpty()) highlighted = NO_HIGHLIGHT;
        else if (highlighted < 0) highlighted = 0;
        else if (highlighted >= displayed.size()) highlighted = displayed.size() - 1;
        notifyDataSetChanged();
    }

    public List<Track> getDisplayed() {
        return displayed;
    }

    public int getHighlighted() {
        return highlighted;
    }

    public void clearHighlight() {
        highlighted = displayed.isEmpty() ? NO_HIGHLIGHT : 0;
        notifyDataSetChanged();
    }

    /** Circular, like every other list. Returns the new position. */
    public int moveHighlight(int direction) {
        if (displayed.isEmpty()) return NO_HIGHLIGHT;
        int size = displayed.size();
        highlighted = highlighted == NO_HIGHLIGHT ? (direction < 0 ? size - 1 : 0)
                : ((highlighted + direction) % size + size) % size;
        notifyDataSetChanged();
        return highlighted;
    }

    public int positionOf(Track track) {
        return track == null ? -1 : displayed.indexOf(track);
    }

    @Override
    public int getCount() {
        return displayed.size();
    }

    @Override
    public Track getItem(int position) {
        return displayed.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(final int position, View convertView, ViewGroup parent) {
        View view = convertView != null ? convertView
                : LayoutInflater.from(context).inflate(R.layout.list_item_track, parent, false);
        Track track = displayed.get(position);
        DeviceThemes.Palette p = DeviceThemeManager.current(context);
        boolean on = position == highlighted;
        boolean current = track.equals(MusicManager.getCurrentTrack()) && MusicManager.isActive();
        view.setBackgroundColor(on ? p.ink : Color.TRANSPARENT);
        int main = on ? p.screen : p.ink;
        int dim = on ? p.screen : p.dim;

        TextView marker = view.findViewById(R.id.track_marker);
        TextView title = view.findViewById(R.id.track_title);
        TextView artist = view.findViewById(R.id.track_artist);
        TextView duration = view.findViewById(R.id.track_duration);
        marker.setText(current ? (MusicManager.isPlaying() ? ">" : "|") : "");
        title.setText(track.title);
        artist.setText(track.displayArtists());
        artist.setVisibility(track.displayArtists().isEmpty() ? View.GONE : View.VISIBLE);
        duration.setText(track.displayDuration());
        marker.setTextColor(main);
        title.setTextColor(main);
        artist.setTextColor(dim);
        duration.setTextColor(dim);

        view.setOnClickListener(v -> {
            if (listener != null) listener.onTrackClicked(position);
        });
        FontManager.apply(view, FontManager.getJersey25(context));
        ZoomManager.apply(context, view);
        return view;
    }
}
