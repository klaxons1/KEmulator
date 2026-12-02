package emulator.ui.swt;

final class WatcherColorEdit {
	private final WatcherColorField field;
	private final int original;
	private int lastPreview;
	private boolean previewApplied;

	WatcherColorEdit(WatcherColorField field) {
		this.field = field;
		original = field.get();
	}

	int getOriginal() {
		return original;
	}

	int preview(int value) {
		field.set(value);
		lastPreview = field.get();
		previewApplied = true;
		return lastPreview;
	}

	boolean cancel() {
		if (!previewApplied) return true;
		if (field.get() != lastPreview) return false;
		field.set(original);
		return true;
	}
}
