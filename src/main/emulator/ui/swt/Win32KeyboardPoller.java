/*
Copyright (c) 2025 Arman Jussupgaliyev
*/
package emulator.ui.swt;

import emulator.ReflectUtil;
import emulator.Utils;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Canvas;
import org.eclipse.swt.widgets.Shell;

import java.lang.reflect.Method;

public class Win32KeyboardPoller {

	private static final boolean[] MAIN_KEYS = supportedKeys(false);
	private static final boolean[] M3G_KEYS = supportedKeys(true);
	private final EmulatorScreen screen;
	private final KeyboardStateTracker keyboard = new KeyboardStateTracker();
	private final KeyboardStateTracker.KeyStateReader keyStateReader;
	private long lastPollTime;

	public Win32KeyboardPoller(EmulatorScreen screen) {
		this.screen = screen;
		keyStateReader = Utils.win ? createKeyStateReader() : null;
	}

	private static KeyboardStateTracker.KeyStateReader createKeyStateReader() {
		try {
			Class<?> os = Class.forName("org.eclipse.swt.internal.win32.OS");
			Method method = ReflectUtil.getMethod(os, "GetAsyncKeyState", int.class);
			if (method != null) return key -> (Short) method.invoke(null, key);
		} catch (Throwable ignored) {}
		try {
			return new JnaKeyStateReader();
		} catch (Throwable e) {
			System.err.println("Unable to initialize Windows keyboard polling: " + e);
			return null;
		}
	}

	private static final class JnaKeyStateReader implements KeyboardStateTracker.KeyStateReader {
		private final com.sun.jna.platform.win32.User32 user32 = com.sun.jna.platform.win32.User32.INSTANCE;

		public short get(int key) {
			return user32.GetAsyncKeyState(key);
		}
	}

	public synchronized void pollKeyboard(Canvas canvas) {
		if (!Utils.win || canvas == null || canvas.isDisposed()) return;
		long now = System.nanoTime();
		if (lastPollTime != 0 && now - lastPollTime < 10_000_000L) return;
		lastPollTime = now;
		Shell shell = canvas.getShell();
		boolean active = keyStateReader != null && canvas.getDisplay().getActiveShell() == shell &&
				shell.isVisible() && canvas.isFocusControl();
		try {
			boolean mainScreen = shell == screen.getShell();
			keyboard.poll(active, keyStateReader, mainScreen ? MAIN_KEYS : M3G_KEYS,
					key -> screen.onKeyUp(mainScreen ? convertKey(key) : convertM3GKey(key), shell));
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	static boolean[] supportedKeys(boolean m3g) {
		boolean[] keys = new boolean[256];
		for (int i = 0; i < keys.length; i++) keys[i] = (m3g ? convertM3GKey(i) : convertKey(i)) > 0;
		return keys;
	}

	static int convertM3GKey(int key) {
		switch (key) {
			case 16: return SWT.SHIFT;
			case 17: return SWT.CONTROL;
			case 37: return SWT.ARROW_LEFT;
			case 38: return SWT.ARROW_UP;
			case 39: return SWT.ARROW_RIGHT;
			case 40: return SWT.ARROW_DOWN;
			case 'W': case 'A': case 'S': case 'D': return key + ('a' - 'A');
			default: return -1;
		}
	}

	private static int convertKey(int n) {
		if (n <= 7) return -1;
		if (n >= 14 && n <= 31) return -1;
		if (n >= 91 && n <= 95) return -1;
		if (n >= 41 && n <= 47) return -1;
		if (n >= 124 && n <= 186) return -1;
		if (n > 190) return -1;
		if (n >= 'A' && n <= 'Z') n -= 'A' - 'a';
		else if (n >= 96 && n <= 105) n = n - 96 + '0';
		else if (n >= 112 && n <= 123) n = n - 112 + 10;
		else switch (n) {
				case 33:
					n = 5;
					break;
				case 34:
					n = 6;
					break;
				case 35:
					n = 8;
					break;
				case 36:
					n = 7;
					break;
				case 37:
					n = 3;
					break;
				case 38:
					n = 1;
					break;
				case 39:
					n = 4;
					break;
				case 40:
					n = 2;
					break;
				case 106:
					n = '*';
					break;
				case 107:
					n = '+';
					break;
				case 109:
					n = '-';
					break;
				case 110:
					n = '.';
					break;
				case 111:
					n = '/';
					break;
				case 187:
					n = '=';
					break;
				case 188:
					n = ',';
					break;
				case 189:
					n = '-';
					break;
				case 190:
					n = '.';
					break;
			}
		return n;
	}

}
