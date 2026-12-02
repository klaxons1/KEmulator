package emulator.ui.swt;

import org.eclipse.swt.SWT;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class KeyboardStateTrackerTest {
	private static final class Reader implements KeyboardStateTracker.KeyStateReader {
		final short[] states = new short[256];
		int calls;

		public short get(int key) {
			calls++;
			short state = states[key];
			states[key] &= ~1;
			return state;
		}
	}

	public static void main(String[] args) throws Exception {
		KeyboardStateTracker tracker = new KeyboardStateTracker();
		Reader reader = new Reader();
		List<Integer> released = new ArrayList<>();
		boolean[] relevant = new boolean[256];
		Arrays.fill(relevant, true);

		reader.states[65] = (short) 0x8000;
		tracker.poll(true, reader, relevant, released::add);
		check(reader.calls == 256 && released.isEmpty(), "initial press");
		tracker.poll(true, reader, relevant, released::add);
		check(released.isEmpty(), "held key");
		reader.states[65] = 0;
		tracker.poll(true, reader, relevant, released::add);
		check(released.equals(Arrays.asList(65)), "release");
		tracker.poll(true, reader, relevant, released::add);
		check(released.size() == 1, "duplicate release");

		released.clear();
		reader.states[66] = 1;
		tracker.poll(true, reader, relevant, released::add);
		tracker.poll(true, reader, relevant, released::add);
		check(released.equals(Arrays.asList(66)), "short key transition");

		released.clear();
		reader.states[65] = (short) 0x8000;
		reader.states[66] = (short) 0x8000;
		tracker.poll(true, reader, relevant, released::add);
		int calls = reader.calls;
		tracker.poll(false, reader, relevant, released::add);
		check(reader.calls == calls, "inactive poll read native state");
		check(released.equals(Arrays.asList(65, 66)), "focus loss releases held keys");
		tracker.poll(false, reader, relevant, released::add);
		check(released.size() == 2, "duplicate focus-loss release");

		released.clear();
		reader.states[65] = 1;
		reader.states[66] = (short) 0x8000;
		tracker.poll(true, reader, relevant, released::add);
		reader.states[66] = 0;
		tracker.poll(true, reader, relevant, released::add);
		check(released.equals(Arrays.asList(66)), "focus regain ignores stale transitions but tracks held keys");
		Arrays.fill(relevant, false);
		relevant[65] = true;
		calls = reader.calls;
		tracker.poll(true, reader, relevant, released::add);
		check(reader.calls - calls == 1, "only relevant keys should be polled");
		check(Win32KeyboardPoller.convertM3GKey('W') == 'w', "M3G letter mapping");
		check(Win32KeyboardPoller.convertM3GKey(16) == SWT.SHIFT, "M3G shift mapping");
		check(Win32KeyboardPoller.convertM3GKey(17) == SWT.CONTROL, "M3G control mapping");
		check(Win32KeyboardPoller.convertM3GKey(37) == SWT.ARROW_LEFT, "M3G left mapping");
		check(Win32KeyboardPoller.convertM3GKey(38) == SWT.ARROW_UP, "M3G up mapping");
		check(Win32KeyboardPoller.convertM3GKey(39) == SWT.ARROW_RIGHT, "M3G right mapping");
		check(Win32KeyboardPoller.convertM3GKey(40) == SWT.ARROW_DOWN, "M3G down mapping");
		check(Win32KeyboardPoller.convertM3GKey(0) == -1, "M3G unknown mapping");
		boolean[] mainKeys = Win32KeyboardPoller.supportedKeys(false);
		boolean[] m3gKeys = Win32KeyboardPoller.supportedKeys(true);
		check(mainKeys['W'] && mainKeys[38] && !mainKeys[0], "main key selection");
		check(m3gKeys['W'] && m3gKeys[16] && m3gKeys[38] && !m3gKeys['Q'], "M3G key selection");
		System.out.println("KeyboardStateTrackerTest passed");
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
