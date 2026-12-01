package com.nadav.intervaltimer;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;

/** Serves the backup file to other apps from the share sheet (read-only, granted per share). */
public class BackupProvider extends ContentProvider {
    public static final String AUTHORITY = "com.nadav.intervaltimer.backup";
    public static final String NAME = "Interval-Timer-backup.json";

    public static File file(android.content.Context c) {
        File dir = new File(c.getCacheDir(), "share");
        dir.mkdirs();
        return new File(dir, NAME);
    }

    public static Uri uri() {
        return Uri.parse("content://" + AUTHORITY + "/" + NAME);
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sort) {
        File f = file(getContext());
        String[] cols = projection != null ? projection
                : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        ArrayList<String> names = new ArrayList<>();
        ArrayList<Object> vals = new ArrayList<>();
        for (String c : cols) {
            if (OpenableColumns.DISPLAY_NAME.equals(c)) { names.add(c); vals.add(NAME); }
            else if (OpenableColumns.SIZE.equals(c)) { names.add(c); vals.add(f.length()); }
        }
        MatrixCursor m = new MatrixCursor(names.toArray(new String[0]), 1);
        m.addRow(vals.toArray());
        return m;
    }

    @Override
    public String getType(Uri uri) {
        return "application/json";
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        return ParcelFileDescriptor.open(file(getContext()), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) { return null; }

    @Override
    public int delete(Uri uri, String selection, String[] args) { return 0; }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] args) { return 0; }
}
