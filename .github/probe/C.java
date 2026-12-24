package t.control;
import android.app.Activity; import android.graphics.*; import android.os.*; import android.view.*; import android.widget.*;
public class C extends Activity {
    static { System.loadLibrary("control"); }
    static native void draw(Surface s, int tick);
    volatile Surface surface; volatile boolean on;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String m = String.valueOf(getIntent().getStringExtra("m"));
        FrameLayout root = new FrameLayout(this);
        if (!m.contains("nobg")) root.setBackgroundColor(Color.BLACK);
        SurfaceView v = new SurfaceView(this);
        if (m.contains("overlay")) v.setZOrderMediaOverlay(true);
        if (m.contains("top")) v.setZOrderOnTop(true);
        if (m.contains("clear")) getWindow().setFormat(PixelFormat.TRANSLUCENT);
        final boolean canvas = m.contains("canvas");
        v.getHolder().addCallback(new SurfaceHolder.Callback() {
            public void surfaceCreated(SurfaceHolder h) { surface = h.getSurface(); }
            public void surfaceChanged(SurfaceHolder h, int f, int w, int hh) { surface = h.getSurface(); }
            public void surfaceDestroyed(SurfaceHolder h) { surface = null; }
        });
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(644, 859, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        root.addView(v, p);
        Button k = new Button(this); k.setText("Key");
        root.addView(k, new FrameLayout.LayoutParams(-1, 200, Gravity.BOTTOM));
        setContentView(root);
        getWindow().getInsetsController().hide(WindowInsets.Type.systemBars());
        on = true;
        new Thread() { public void run() {
            for (int i = 0; on; i++) {
                Surface s = surface;
                try {
                    if (s != null && s.isValid()) {
                        if (canvas) { Canvas c = s.lockCanvas(null); c.drawColor(i % 2 == 0 ? 0xff0000ff : 0xff0000f0); s.unlockCanvasAndPost(c); } else draw(s, i);
                    }
                    Thread.sleep(500);
                } catch (Exception e) { android.util.Log.w("CONTROL", "" + e); }
            }
        } }.start();
    }
    @Override protected void onDestroy() { on = false; super.onDestroy(); }
}
