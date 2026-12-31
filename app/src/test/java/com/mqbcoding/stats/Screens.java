package com.mqbcoding.stats;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.HardwareRenderer;
import android.graphics.PixelFormat;
import android.graphics.RenderNode;
import android.media.Image;
import android.media.ImageReader;
import android.view.View;

import java.io.File;
import java.io.FileOutputStream;

/** Saves what a test sees to app/build/screens. */
final class Screens {
    private Screens() {
    }

    static void save(String name, View... layers) throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(layers[0].getWidth(), layers[0].getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        for (int i = 0; i < layers.length; i++) {
            if (i > 0) {
                canvas.drawColor(0x52000000);
            }
            canvas.save();
            if (layers[i].getHeight() < bitmap.getHeight()) {
                canvas.translate((bitmap.getWidth() - layers[i].getWidth()) / 2f,
                        (bitmap.getHeight() - layers[i].getHeight()) / 2f);
            }
            canvas.drawBitmap(render(layers[i]), 0, 0, null);
            canvas.restore();
        }
        File folder = new File(System.getProperty("screens", "build/screens"));
        folder.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(folder, name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    /** Draws with the hardware renderer, because rounded corners are not clipped otherwise. */
    private static Bitmap render(View view) {
        ImageReader reader = ImageReader.newInstance(view.getWidth(), view.getHeight(), PixelFormat.RGBA_8888, 1);
        HardwareRenderer renderer = new HardwareRenderer();
        renderer.setSurface(reader.getSurface());
        renderer.setOpaque(false);
        RenderNode node = new RenderNode("screen");
        node.setPosition(0, 0, view.getWidth(), view.getHeight());
        view.draw(node.beginRecording());
        node.endRecording();
        renderer.setContentRoot(node);
        renderer.createRenderRequest().syncAndDraw();
        try (Image image = reader.acquireNextImage()) {
            Image.Plane plane = image.getPlanes()[0];
            Bitmap wide = Bitmap.createBitmap(plane.getRowStride() / plane.getPixelStride(), view.getHeight(),
                    Bitmap.Config.ARGB_8888);
            wide.copyPixelsFromBuffer(plane.getBuffer());
            return Bitmap.createBitmap(wide, 0, 0, view.getWidth(), view.getHeight());
        } finally {
            renderer.destroy();
            reader.close();
        }
    }
}
