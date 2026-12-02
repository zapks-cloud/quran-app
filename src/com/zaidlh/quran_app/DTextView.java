package com.zaidlh.quran_app;

import android.content.Context;
import android.widget.TextView;

/** TextView that follows the digit-style setting. Spanned text (the Quran text) is never touched. */
final class DTextView extends TextView {
  DTextView(Context c) { super(c); }

  @Override public void setText(CharSequence t, BufferType type) {
    if (Arabic.latin && t instanceof String) t = Arabic.d((String) t);
    super.setText(t, type);
  }
}
