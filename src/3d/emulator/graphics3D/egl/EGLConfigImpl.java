package emulator.graphics3D.egl;

import javax.microedition.khronos.egl.EGLConfig;
import java.util.Hashtable;

/**
 * EGLConfigImpl
 */
public final class EGLConfigImpl extends EGLConfig {
	private static Hashtable configsById;
	int id;

	private EGLConfigImpl(final int id) {
		super();
		synchronized (EGLConfigImpl.configsById) {
			this.id = id;
			EGLConfigImpl.configsById.put(new Integer(id), this);
		}
	}

	public static EGLConfigImpl getOrCreate(final int id) {
		synchronized (EGLConfigImpl.configsById) {
			final EGLConfigImpl config;
			if ((config = (EGLConfigImpl) EGLConfigImpl.configsById.get(new Integer(id))) == null) {
				return new EGLConfigImpl(id);
			}
			return config;
		}
	}

	public static int copyConfigsAndGetCount(final EGLConfig[] configs) {
		if (configs != null) {
			EGLConfigImpl.configsById.values().toArray(configs);
		}
		return EGLConfigImpl.configsById.values().size();
	}

	public final String toString() {
		return "EGLConfigImpl[" + this.id + "]";
	}

	static {
		EGLConfigImpl.configsById = new Hashtable();
	}
}
