package emulator.graphics3D.egl;

import javax.microedition.khronos.egl.EGLSurface;
import javax.microedition.lcdui.Graphics;
import java.util.Hashtable;

/**
 * EGLSurfaceImpl
 */
public final class EGLSurfaceImpl extends EGLSurface {
	static final Hashtable surfacesById;
	private int id;
	private Graphics graphics;

	private EGLSurfaceImpl(final int id, final int width, final int height) {
		super();
		synchronized (EGLSurfaceImpl.surfacesById) {
			this.id = id;
			EGLSurfaceImpl.surfacesById.put(new Integer(id), this);
		}
	}

	public static EGLSurfaceImpl getOrCreate(final int id, final int width, final int height) {
		synchronized (EGLSurfaceImpl.surfacesById) {
			final EGLSurfaceImpl surface;
			if ((surface = (EGLSurfaceImpl) EGLSurfaceImpl.surfacesById.get(new Integer(id))) == null) {
				return new EGLSurfaceImpl(id, width, height);
			}
			return surface;
		}
	}

	public static EGLSurfaceImpl getOrCreate(final int id) {
		return getOrCreate(id, -1, -1);
	}

	public final String toString() {
		return "EGLSurfaceImpl[" + this.id + "]";
	}

	public final void setGraphics(final Graphics graphics) {
		this.graphics = graphics;
	}

	public final Graphics getGraphics() {
		return this.graphics;
	}

	static {
		surfacesById = new Hashtable();
	}
}
