package javax.microedition.util;

import android.app.Activity;
import android.content.Context;

public class ContextHolder {
    public static Activity getActivity() { return null; }
    public static Context getAppContext() { return null; }
    public static int getDisplayWidth() { return 0; }
    public static int getDisplayHeight() { return 0; }
}
