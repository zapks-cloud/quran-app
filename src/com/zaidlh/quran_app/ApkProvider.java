package com.zaidlh.quran_app;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;

/** Serves the downloaded update APK to the system installer (content://<pkg>.apk/update.apk). */
public class ApkProvider extends ContentProvider {
  private File file() {
    return new File(new File(getContext().getCacheDir(), "updates"), "update.apk");
  }
  @Override public boolean onCreate() { return true; }
  @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
    return ParcelFileDescriptor.open(file(), ParcelFileDescriptor.MODE_READ_ONLY);
  }
  @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) {
    MatrixCursor c = new MatrixCursor(new String[] {"_display_name", "_size"});
    c.addRow(new Object[] {"update.apk", file().length()});
    return c;
  }
  @Override public String getType(Uri uri) { return "application/vnd.android.package-archive"; }
  @Override public Uri insert(Uri u, ContentValues v) { return null; }
  @Override public int delete(Uri u, String s, String[] a) { return 0; }
  @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
