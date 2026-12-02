package emulator.ui.swt;

import org.eclipse.swt.SWT;
import org.eclipse.swt.events.MouseAdapter;
import org.eclipse.swt.events.MouseEvent;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.PaletteData;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.*;

import java.util.Locale;

final class WatcherColorPicker {
	private static final int PALETTE_WIDTH = 192;
	private static final int PALETTE_HEIGHT = 128;

	private final Watcher watcher;
	private final WatcherColorField field;
	private final Shell parent;
	private final Shell shell;
	private final WatcherColorEdit edit;
	private final Spinner[] channels = new Spinner[4];
	private Canvas palette;
	private Canvas preview;
	private Scale hueControl;
	private Text hex;
	private Button ok;
	private Image paletteImage;
	private int paletteHue = -1;
	private int color;
	private boolean accepted;
	private boolean updating;
	private float hue;
	private float saturation;
	private float brightness;

	WatcherColorPicker(Watcher watcher, Shell parent, WatcherColorField field) {
		this.watcher = watcher;
		this.parent = parent;
		this.field = field;
		this.edit = new WatcherColorEdit(field);
		this.color = edit.getOriginal();
		this.shell = new Shell(parent, SWT.DIALOG_TRIM | SWT.RESIZE);
		shell.setText("Edit color");
		shell.setLayout(new GridLayout(2, false));
		createControls();
		setFromColor(color);
		updateControls();
		shell.addListener(SWT.Dispose, e -> onDispose());
		shell.pack();
		shell.setMinimumSize(shell.getSize());
	}

	void open() {
		shell.open();
	}

	boolean isOpen() {
		return !shell.isDisposed();
	}

	void activate() {
		shell.forceActive();
	}

	private void createControls() {
		palette = new Canvas(shell, SWT.BORDER | SWT.DOUBLE_BUFFERED);
		GridData paletteLayout = new GridData(SWT.FILL, SWT.FILL, false, false);
		paletteLayout.widthHint = PALETTE_WIDTH;
		paletteLayout.heightHint = PALETTE_HEIGHT;
		paletteLayout.verticalSpan = 2;
		palette.setLayoutData(paletteLayout);
		palette.addPaintListener(e -> paintPalette(e.gc));
		palette.addMouseListener(new MouseAdapter() {
			@Override public void mouseDown(MouseEvent e) {
				if (e.button == 1) pickPalette(e.x, e.y);
			}
		});
		palette.addMouseMoveListener(e -> {
			if ((e.stateMask & SWT.BUTTON1) != 0) pickPalette(e.x, e.y);
		});

		Composite values = new Composite(shell, SWT.NONE);
		values.setLayoutData(new GridData(SWT.FILL, SWT.TOP, true, false));
		values.setLayout(new GridLayout(2, false));
		String[] names = {"Red", "Green", "Blue", "Alpha"};
		for (int i = 0; i < (field.hasAlpha ? 4 : 3); i++) {
			new Label(values, SWT.NONE).setText(names[i]);
			Spinner spinner = new Spinner(values, SWT.BORDER);
			spinner.setMaximum(255);
			spinner.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
			spinner.addModifyListener(e -> channelsChanged());
			channels[i] = spinner;
		}
		new Label(values, SWT.NONE).setText(field.hasAlpha ? "Hex ARGB" : "Hex RGB");
		hex = new Text(values, SWT.BORDER | SWT.SINGLE);
		hex.setTextLimit(field.hasAlpha ? 8 : 6);
		hex.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		hex.addModifyListener(e -> hexChanged());

		preview = new Canvas(shell, SWT.BORDER | SWT.DOUBLE_BUFFERED);
		GridData previewLayout = new GridData(SWT.FILL, SWT.FILL, true, false);
		previewLayout.heightHint = 26;
		preview.setLayoutData(previewLayout);
		preview.addPaintListener(e -> paintSwatch(e.gc, preview.getClientArea(), color, field.hasAlpha));

		Composite hueRow = new Composite(shell, SWT.NONE);
		hueRow.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		hueRow.setLayout(new GridLayout(2, false));
		new Label(hueRow, SWT.NONE).setText("Hue");
		hueControl = new Scale(hueRow, SWT.HORIZONTAL);
		hueControl.setMaximum(359);
		hueControl.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		hueControl.addListener(SWT.Selection, e -> {
			if (updating) return;
			hue = hueControl.getSelection() / 360f;
			applyPaletteColor();
		});

		Composite buttons = new Composite(shell, SWT.NONE);
		buttons.setLayoutData(new GridData(SWT.END, SWT.CENTER, true, false, 2, 1));
		buttons.setLayout(new GridLayout(2, true));
		ok = new Button(buttons, SWT.PUSH);
		ok.setText("OK");
		ok.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		ok.addListener(SWT.Selection, e -> { accepted = true; shell.dispose(); });
		Button cancel = new Button(buttons, SWT.PUSH);
		cancel.setText("Cancel");
		cancel.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		cancel.addListener(SWT.Selection, e -> shell.dispose());
		shell.setDefaultButton(ok);
		shell.addListener(SWT.Traverse, e -> {
			if (e.detail == SWT.TRAVERSE_ESCAPE) {
				e.doit = false;
				shell.dispose();
			}
		});
	}

	private void channelsChanged() {
		if (updating || channels[2] == null || (field.hasAlpha && channels[3] == null)) return;
		int alpha = field.hasAlpha ? channels[3].getSelection() : 0;
		int value = alpha << 24 | channels[0].getSelection() << 16 | channels[1].getSelection() << 8 | channels[2].getSelection();
		setFromColor(value);
		apply(value);
	}

	private void hexChanged() {
		if (updating) return;
		String text = hex.getText();
		boolean valid = text.length() == (field.hasAlpha ? 8 : 6) && text.matches("[0-9a-fA-F]+");
		ok.setEnabled(valid);
		if (!valid) return;
		int value = (int) Long.parseLong(text, 16);
		setFromColor(value);
		apply(value);
	}

	private void setFromColor(int value) {
		float[] hsb = java.awt.Color.RGBtoHSB(value >> 16 & 255, value >> 8 & 255, value & 255, null);
		hue = hsb[0];
		saturation = hsb[1];
		brightness = hsb[2];
	}

	private void pickPalette(int x, int y) {
		Rectangle bounds = palette.getClientArea();
		if (bounds.width < 2 || bounds.height < 2) return;
		saturation = Math.max(0, Math.min(bounds.width - 1, x)) / (float) (bounds.width - 1);
		brightness = 1f - Math.max(0, Math.min(bounds.height - 1, y)) / (float) (bounds.height - 1);
		applyPaletteColor();
	}

	private void applyPaletteColor() {
		int rgb = java.awt.Color.HSBtoRGB(hue, saturation, brightness) & 0xffffff;
		apply((field.hasAlpha ? color & 0xff000000 : 0) | rgb);
	}

	private void apply(int value) {
		try {
			color = edit.preview(value);
			updateControls();
			watcher.run();
		} catch (RuntimeException ex) {
			MessageBox message = new MessageBox(shell, SWT.ICON_ERROR | SWT.OK);
			message.setText("Color editor");
			message.setMessage("Could not update the color: " + ex);
			message.open();
		}
	}

	private void updateControls() {
		updating = true;
		try {
			channels[0].setSelection(color >> 16 & 255);
			channels[1].setSelection(color >> 8 & 255);
			channels[2].setSelection(color & 255);
			if (field.hasAlpha) channels[3].setSelection(color >>> 24);
			String value = String.format(Locale.ROOT, field.hasAlpha ? "%08X" : "%06X", field.hasAlpha ? color : color & 0xffffff);
			if (!value.equalsIgnoreCase(hex.getText())) hex.setText(value);
			ok.setEnabled(true);
			hueControl.setSelection(Math.min(359, Math.round(hue * 360)));
			palette.redraw();
			preview.redraw();
		} finally {
			updating = false;
		}
	}

	private void paintPalette(GC gc) {
		int h = Math.min(359, Math.round(hue * 360));
		if (paletteImage == null || paletteHue != h) {
			if (paletteImage != null) paletteImage.dispose();
			ImageData data = new ImageData(PALETTE_WIDTH, PALETTE_HEIGHT, 24, new PaletteData(0xff0000, 0xff00, 0xff));
			for (int y = 0; y < PALETTE_HEIGHT; y++) {
				for (int x = 0; x < PALETTE_WIDTH; x++) {
					int rgb = java.awt.Color.HSBtoRGB(hue, x / (float) (PALETTE_WIDTH - 1), 1f - y / (float) (PALETTE_HEIGHT - 1));
					data.setPixel(x, y, rgb & 0xffffff);
				}
			}
			paletteImage = new Image(shell.getDisplay(), data);
			paletteHue = h;
		}
		Rectangle bounds = palette.getClientArea();
		gc.drawImage(paletteImage, 0, 0, PALETTE_WIDTH, PALETTE_HEIGHT, 0, 0, bounds.width, bounds.height);
		int x = Math.round(saturation * (bounds.width - 1));
		int y = Math.round((1f - brightness) * (bounds.height - 1));
		gc.setForeground(shell.getDisplay().getSystemColor(SWT.COLOR_WHITE));
		gc.drawOval(x - 4, y - 4, 8, 8);
		gc.setForeground(shell.getDisplay().getSystemColor(SWT.COLOR_BLACK));
		gc.drawOval(x - 3, y - 3, 6, 6);
	}

	static void paintSwatch(GC gc, Rectangle bounds, int color, boolean hasAlpha) {
		Color light = gc.getDevice().getSystemColor(SWT.COLOR_WHITE);
		Color dark = gc.getDevice().getSystemColor(SWT.COLOR_GRAY);
		for (int y = 0; y < bounds.height; y += 4) {
			for (int x = 0; x < bounds.width; x += 4) {
				gc.setBackground(((x + y) / 4 & 1) == 0 ? light : dark);
				gc.fillRectangle(bounds.x + x, bounds.y + y, Math.min(4, bounds.width - x), Math.min(4, bounds.height - y));
			}
		}
		Color fill = new Color(gc.getDevice(), color >> 16 & 255, color >> 8 & 255, color & 255);
		gc.setBackground(fill);
		gc.setAlpha(hasAlpha ? color >>> 24 : 255);
		gc.fillRectangle(bounds);
		gc.setAlpha(255);
		gc.setForeground(gc.getDevice().getSystemColor(SWT.COLOR_BLACK));
		gc.drawRectangle(bounds.x, bounds.y, bounds.width - 1, bounds.height - 1);
		fill.dispose();
	}

	private void onDispose() {
		if (paletteImage != null) paletteImage.dispose();
		if (!accepted) {
			try {
				if (!edit.cancel() && !parent.isDisposed()) {
					MessageBox message = new MessageBox(parent, SWT.ICON_WARNING | SWT.OK);
					message.setText("Color editor");
					message.setMessage("The color changed outside the editor. It was not restored.");
					message.open();
				}
			} catch (RuntimeException ex) {
				if (!parent.isDisposed()) {
					MessageBox message = new MessageBox(parent, SWT.ICON_ERROR | SWT.OK);
					message.setText("Color editor");
					message.setMessage("Could not restore the color: " + ex);
					message.open();
				}
			}
		}
		if (!parent.isDisposed()) watcher.run();
	}
}
