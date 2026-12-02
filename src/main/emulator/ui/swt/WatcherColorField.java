package emulator.ui.swt;

import javax.microedition.m3g.Background;
import javax.microedition.m3g.Fog;
import javax.microedition.m3g.Light;
import javax.microedition.m3g.Material;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

final class WatcherColorField {
	private final Object target;
	private final int materialTarget;
	final boolean hasAlpha;

	private WatcherColorField(Object target, int materialTarget, boolean hasAlpha) {
		this.target = target;
		this.materialTarget = materialTarget;
		this.hasAlpha = hasAlpha;
	}

	static WatcherColorField forField(Object target, Field field) {
		if (target == null || field.getType() != int.class || Modifier.isStatic(field.getModifiers())) return null;
		Class<?> owner = field.getDeclaringClass();
		String name = field.getName();
		if (owner == Background.class && target instanceof Background && name.equals("color"))
			return new WatcherColorField(target, 0, true);
		if (owner == Light.class && target instanceof Light && name.equals("color"))
			return new WatcherColorField(target, 0, false);
		if (owner == Fog.class && target instanceof Fog && name.equals("color"))
			return new WatcherColorField(target, 0, false);
		if (owner == Material.class && target instanceof Material) {
			if (name.equals("ambientColor")) return new WatcherColorField(target, Material.AMBIENT, false);
			if (name.equals("diffuseColor")) return new WatcherColorField(target, Material.DIFFUSE, true);
			if (name.equals("emissiveColor")) return new WatcherColorField(target, Material.EMISSIVE, false);
			if (name.equals("specularColor")) return new WatcherColorField(target, Material.SPECULAR, false);
		}
		return null;
	}

	int get() {
		if (target instanceof Background) return ((Background) target).getColor();
		if (target instanceof Light) return ((Light) target).getColor();
		if (target instanceof Fog) return ((Fog) target).getColor();
		return ((Material) target).getColor(materialTarget);
	}

	void set(int color) {
		if (target instanceof Background) ((Background) target).setColor(color);
		else if (target instanceof Light) ((Light) target).setColor(color);
		else if (target instanceof Fog) ((Fog) target).setColor(color);
		else ((Material) target).setColor(materialTarget, color);
	}
}
