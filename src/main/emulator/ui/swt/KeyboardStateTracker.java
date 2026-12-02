package emulator.ui.swt;

import java.util.function.IntConsumer;

final class KeyboardStateTracker {
	interface KeyStateReader {
		short get(int key) throws Exception;
	}

	private final boolean[] pressed = new boolean[256];
	private boolean wasActive;

	void poll(boolean active, KeyStateReader reader, boolean[] relevantKeys, IntConsumer onRelease) throws Exception {
		for (int i = 0; i < pressed.length; i++) {
			boolean down = false;
			if (active && relevantKeys[i]) {
				short state = reader.get(i);
				// Ignore transitions accumulated while the canvas was inactive.
				down = (state & 0x8000) != 0 || (wasActive && (state & 1) != 0);
			}
			if (pressed[i] && !down) {
				pressed[i] = false;
				onRelease.accept(i);
			} else {
				pressed[i] = down;
			}
		}
		wasActive = active;
	}
}
