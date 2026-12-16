package com.aicon.rihla;

import android.app.Application;

public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        UiStyle.applyNightMode(this);
        Template.seedOnce(this);
        Template.syncSeeded(this);
    }
}
