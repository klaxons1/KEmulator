package emulator.graphics2D.awt;

import emulator.graphics2D.IFont;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * FontAWT
 */
public final class FontAWT implements IFont {
	private Font font;
	private FontMetrics metrics;
	private static Font nokiaFont, s60Font;
	private static final int CACHE_LIMIT = 128;
	private static final Map<FontKey, FontAWT> CACHE = new LinkedHashMap<FontKey, FontAWT>(32, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<FontKey, FontAWT> entry) {
			return size() > CACHE_LIMIT;
		}
	};

	public static FontAWT getCached(String name, int size, int style, boolean height) {
		FontKey key = new FontKey(name, size, style, height);
		synchronized (CACHE) {
			FontAWT font = CACHE.get(key);
			if (font == null) {
				font = new FontAWT(name, size, style, height);
				CACHE.put(key, font);
			}
			return font;
		}
	}

	private static final class FontKey {
		private final String name;
		private final int size;
		private final int style;
		private final boolean height;

		private FontKey(String name, int size, int style, boolean height) {
			this.name = name;
			this.size = size;
			this.style = style;
			this.height = height;
		}

		@Override
		public boolean equals(Object other) {
			if (this == other) return true;
			if (!(other instanceof FontKey)) return false;
			FontKey key = (FontKey) other;
			return size == key.size && style == key.style && height == key.height && Objects.equals(name, key.name);
		}

		@Override
		public int hashCode() {
			int result = name == null ? 0 : name.hashCode();
			result = 31 * result + size;
			result = 31 * result + style;
			return 31 * result + (height ? 1 : 0);
		}
	}

	public FontAWT(final String s, final int size, final int style, boolean height) {
		super();
//		if ("Series 60".equals(s)) {
//			if (s60Font == null) {
//				try {
//					s60Font = Font.createFont(Font.TRUETYPE_FONT, getClass().getResourceAsStream("/res/s60snr.ttf"));
//				} catch (Exception e) {
//					e.printStackTrace();
//				}
//			}
//			this.font = s60Font.deriveFont(style, size);
//		} else if ("Nokia".equals(s)) {
//			if (nokiaFont == null) {
//				try {
//					nokiaFont = Font.createFont(Font.TRUETYPE_FONT, getClass().getResourceAsStream("/res/Nokia.ttf"));
//				} catch (Exception e) {
//					e.printStackTrace();
//				}
//			}
//			this.font = nokiaFont.deriveFont(style, size);
//		} else {
		this.font = new Font(s, style, size);
//		}
		init(size, height);
	}

	public FontAWT(InputStream fontData, int size) throws IOException {
		try {
			this.font = Font.createFont(Font.TRUETYPE_FONT, fontData);
		} catch (FontFormatException e) {
			throw new javax.microedition.lcdui.FontFormatException(e.toString());
		}
		init(size, false);
	}

	private void init(int size, boolean height) {
		initMetrics();
		if (height && metrics.getHeight() != size) {
			float f = ((float) metrics.charWidth('W') / (float) metrics.getHeight()) * (float) size;
			font = font.deriveFont(f);
			initMetrics();
		}
	}

	private void initMetrics() {
		Graphics graphics = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).getGraphics();
		try {
			this.metrics = graphics.getFontMetrics(this.font);
		} finally {
			graphics.dispose();
		}
	}

	public final int stringWidth(final String s) {
		return this.metrics.stringWidth(s);
	}

	public final Font getAWTFont() {
		return this.font;
	}

	public final int charWidth(final char c) {
		return this.metrics.charWidth(c);
	}

	public final int getHeight() {
		return this.metrics.getHeight();
	}

	public final int getAscent() {
		return this.metrics.getAscent();
	}

	public final int getDescent() {
		return this.metrics.getDescent();
	}

	public final int getMaxAscent() {
		return this.metrics.getMaxAscent();
	}

	public final int getMaxDescent() {
		return this.metrics.getMaxDescent();
	}

	public int getLeading() {
		return metrics.getLeading();
	}

	public int getPixelSize() {
		return font.getSize();
	}

	public String getFamily() {
		return font.getFamily();
	}

	public String getName() {
		return font.getName();
	}

	public String getFontName() {
		return font.getFontName();
	}
}
