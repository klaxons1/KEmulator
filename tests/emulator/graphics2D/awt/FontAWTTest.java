package emulator.graphics2D.awt;

import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.util.concurrent.CountDownLatch;

public final class FontAWTTest {
	public static void main(String[] args) throws Exception {
		checkMetrics("Dialog", 14, Font.PLAIN, false);
		checkMetrics("Monospaced", 20, Font.BOLD | Font.ITALIC, false);
		checkMetrics("Dialog", 22, Font.PLAIN, true);

		FontAWT original = FontAWT.getCached("Dialog", 14, Font.PLAIN, false);
		check(original == FontAWT.getCached("Dialog", 14, Font.PLAIN, false), "cache hit");
		check(original != FontAWT.getCached("Dialog", 14, Font.BOLD, false), "style cache key");
		check(original != FontAWT.getCached("Dialog", 15, Font.PLAIN, false), "size cache key");
		check(original != FontAWT.getCached("Dialog", 14, Font.PLAIN, true), "height cache key");
		check(original != FontAWT.getCached("Monospaced", 14, Font.PLAIN, false), "name cache key");

		final FontAWT[] results = new FontAWT[8];
		final CountDownLatch start = new CountDownLatch(1);
		Thread[] threads = new Thread[results.length];
		for (int i = 0; i < threads.length; i++) {
			final int index = i;
			threads[i] = new Thread(() -> {
				try {
					start.await();
					results[index] = FontAWT.getCached("Serif", 17, Font.ITALIC, false);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			});
			threads[i].start();
		}
		start.countDown();
		for (Thread thread : threads) thread.join();
		check(results[0] != null, "concurrent lookup");
		for (FontAWT result : results) check(result == results[0], "concurrent cache identity");

		for (int i = 0; i < 128; i++) FontAWT.getCached("Dialog", 100 + i, Font.PLAIN, false);
		check(original != FontAWT.getCached("Dialog", 14, Font.PLAIN, false), "bounded cache eviction");
		System.out.println("FontAWTTest passed");
	}

	private static void checkMetrics(String name, int size, int style, boolean height) {
		Font font = new Font(name, style, size);
		Graphics graphics = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).getGraphics();
		try {
			FontMetrics metrics = graphics.getFontMetrics(font);
			if (height && metrics.getHeight() != size) {
				float adjusted = (float) metrics.charWidth('W') / metrics.getHeight() * size;
				font = font.deriveFont(adjusted);
				metrics = graphics.getFontMetrics(font);
			}
			FontAWT actual = FontAWT.getCached(name, size, style, height);
			check(actual.getHeight() == metrics.getHeight(), "height");
			check(actual.getAscent() == metrics.getAscent(), "ascent");
			check(actual.getDescent() == metrics.getDescent(), "descent");
			check(actual.getPixelSize() == font.getSize(), "pixel size");
			check(actual.stringWidth("Hello, Привет!") == metrics.stringWidth("Hello, Привет!"), "string width");
			check(actual.charWidth('W') == metrics.charWidth('W'), "character width");
		} finally {
			graphics.dispose();
		}
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
