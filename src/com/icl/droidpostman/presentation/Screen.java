package com.icl.droidpostman.presentation;

import android.view.View;

interface Screen {
    View view();

    /** Called every time the screen becomes visible. */
    void onShow();
}
