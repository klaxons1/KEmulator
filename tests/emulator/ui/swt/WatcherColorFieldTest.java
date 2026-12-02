package emulator.ui.swt;

import javax.microedition.m3g.Background;
import javax.microedition.m3g.Fog;
import javax.microedition.m3g.Light;
import javax.microedition.m3g.Material;
import java.lang.reflect.Field;

public final class WatcherColorFieldTest {
	private static final class Other {
		int color;
		static int staticColor;
	}

	public static void main(String[] args) throws Exception {
		Background background = new Background();
		checkField(background, Background.class, "color", true, 0x12345678, 0x12345678);
		Light light = new Light();
		checkField(light, Light.class, "color", false, 0x12345678, 0x345678);
		Fog fog = new Fog();
		checkField(fog, Fog.class, "color", false, 0x12345678, 0x345678);
		Material material = new Material();
		checkField(material, Material.class, "ambientColor", false, 0x12345678, 0x345678);
		checkField(material, Material.class, "diffuseColor", true, 0x87654321, 0x87654321);
		checkField(material, Material.class, "emissiveColor", false, 0x87654321, 0x654321);
		checkField(material, Material.class, "specularColor", false, 0x12345678, 0x345678);
		check(material.getColor(Material.AMBIENT) == 0x345678, "editing another material channel changed ambient");
		check(material.getColor(Material.DIFFUSE) == 0x87654321, "editing another material channel changed diffuse");
		check(material.getColor(Material.EMISSIVE) == 0x654321, "editing another material channel changed emissive");
		check(WatcherColorField.forField(new Other(), Other.class.getDeclaredField("color")) == null, "unrecognized color field");
		check(WatcherColorField.forField(new Other(), Other.class.getDeclaredField("staticColor")) == null, "static field");
		check(WatcherColorField.forField(background, Background.class.getDeclaredField("cropX")) == null, "non-color field");
		check(WatcherColorField.forField(null, Background.class.getDeclaredField("color")) == null, "null target");
		check(WatcherColorField.forField(fog, Background.class.getDeclaredField("color")) == null, "wrong target");

		WatcherColorField backgroundColor = WatcherColorField.forField(background, Background.class.getDeclaredField("color"));
		WatcherColorEdit edit = new WatcherColorEdit(backgroundColor);
		check(edit.getOriginal() == 0x12345678, "original value");
		check(edit.preview(0xffaabbcc) == 0xffaabbcc, "preview value");
		check(edit.preview(0x10203040) == 0x10203040, "second preview value");
		check(edit.cancel() && background.getColor() == 0x12345678, "cancel restores original");
		edit = new WatcherColorEdit(backgroundColor);
		edit.preview(0xffaabbcc);
		background.setColor(0x11223344);
		check(!edit.cancel() && background.getColor() == 0x11223344, "cancel preserves external change");
		edit = new WatcherColorEdit(backgroundColor);
		background.setColor(0xff000000);
		check(edit.cancel() && background.getColor() == 0xff000000, "cancel without preview");
		System.out.println("WatcherColorFieldTest passed");
	}

	private static void checkField(Object target, Class<?> owner, String name, boolean alpha, int input, int expected) throws Exception {
		Field field = owner.getDeclaredField(name);
		WatcherColorField color = WatcherColorField.forField(target, field);
		check(color != null, name + " not recognized");
		check(color.hasAlpha == alpha, name + " alpha");
		color.set(input);
		check(color.get() == expected, name + " value");
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
