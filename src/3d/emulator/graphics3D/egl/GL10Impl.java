package emulator.graphics3D.egl;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.system.MemoryUtil;

import javax.microedition.khronos.egl.EGLContext;
import javax.microedition.khronos.opengles.GL10;
import javax.microedition.khronos.opengles.GL10Ext;
import java.nio.*;
import java.util.Hashtable;

/**
 * GL10
 */
public class GL10Impl implements GL10, GL10Ext {
	static int matrixMode;
	// Both glEnable and glDisable set these flags; eglWaitNative uses them when restoring state.
	static boolean lightingStateTouched;
	static boolean fogStateTouched;
	static int clearColorArgb;
	EGLContext eglContext;
	public static Hashtable threadToContext;
	public static Hashtable contextToThread;
	public static Hashtable displayThread;
	public static Hashtable readSurfaceThread;
	public static Hashtable drawSurfaceThread;

	protected Object temp;

	public synchronized void glActiveTexture(final int texture) {
		EGL10Impl.g3d.async(() -> GL13.glActiveTexture(texture));
	}

	public synchronized void glAlphaFunc(final int func, final float reference) {
		EGL10Impl.g3d.async(() -> GL11.glAlphaFunc(func, reference));
	}

	public synchronized void glAlphaFuncx(final int func, final int reference) {
		EGL10Impl.g3d.async(() -> GL11.glAlphaFunc(func, reference / 65536.0f));
	}

	public synchronized void glBindTexture(final int target, final int texture) {
		EGL10Impl.g3d.async(() -> GL11.glBindTexture(target, texture));
	}

	public synchronized void glBlendFunc(final int sourceFactor, final int destinationFactor) {
		EGL10Impl.g3d.async(() -> GL11.glBlendFunc(sourceFactor, destinationFactor));
	}

	public synchronized void glClear(final int mask) {
		EGL10Impl.g3d.sync(() -> GL11.glClear(mask));
	}

	public synchronized void glClearColor(final float red, final float green, final float blue, final float alpha) {
		GL10Impl.clearColorArgb = ((int) (alpha * 255.0f) << 24) + ((int) (red * 255.0f) << 16) + ((int) (green * 255.0f) << 8) + (int) (blue * 255.0f);
		EGL10Impl.g3d.async(() -> GL11.glClearColor(red, green, blue, alpha));
	}

	public synchronized void glClearColorx(final int red, final int green, final int blue, final int alpha) {
		EGL10Impl.g3d.async(() -> this.glClearColor(red / 65536.0f, green / 65536.0f, blue / 65536.0f, alpha / 65536.0f));
	}

	public synchronized void glClearDepthf(final float depth) {
		EGL10Impl.g3d.async(() -> GL11.glClearDepth((double) depth));
	}

	public synchronized void glClearDepthx(final int depth) {
		EGL10Impl.g3d.async(() -> GL11.glClearDepth((double) (depth / 65536.0f)));
	}

	public synchronized void glClearStencil(final int stencil) {
		EGL10Impl.g3d.async(() -> GL11.glClearStencil(stencil));
	}

	public synchronized void glClientActiveTexture(final int texture) {
		EGL10Impl.g3d.async(() -> GL13.glClientActiveTexture(texture));
	}

	public synchronized void glColor4f(final float red, final float green, final float blue, final float alpha) {
		EGL10Impl.g3d.async(() -> GL11.glColor4f(red, green, blue, alpha));
	}

	public synchronized void glColor4x(final int red, final int green, final int blue, final int alpha) {
		EGL10Impl.g3d.async(() -> this.glColor4f(red / 65536.0f, green / 65536.0f, blue / 65536.0f, alpha / 65536.0f));
	}

	public synchronized void glColor4ub(final byte red, final byte green, final byte blue, final byte alpha) {
		EGL10Impl.g3d.async(() -> GL11.glColor4ub(red, green, blue, alpha));
	}

	public synchronized void glColorMask(final boolean red, final boolean green, final boolean blue, final boolean alpha) {
		EGL10Impl.g3d.async(() -> GL11.glColorMask(red, green, blue, alpha));
	}

	public synchronized void glColorPointer(final int size, final int type, final int stride, final Buffer buffer) {
		EGL10Impl.g3d.sync(() -> GL11.glColorPointer(size, type, stride, MemoryUtil.memAddress(buffer)));
	}

	private boolean isPaletteFormat(int format) {
		switch (format) {
			case GL_PALETTE4_RGB8_OES:
			case GL_PALETTE4_RGBA8_OES:
			case GL_PALETTE4_R5_G6_B5_OES:
			case GL_PALETTE4_RGBA4_OES:
			case GL_PALETTE4_RGB5_A1_OES:
			case GL_PALETTE8_RGB8_OES:
			case GL_PALETTE8_RGBA8_OES:
			case GL_PALETTE8_R5_G6_B5_OES:
			case GL_PALETTE8_RGBA4_OES:
			case GL_PALETTE8_RGB5_A1_OES:
				return true;
			default:
				return false;
		}
	}

	public synchronized void glCompressedTexImage2D(int target, int level, int internalformat, int width, int height, int border, int imageSize, Buffer data) {
		if (isPaletteFormat(internalformat)) {
			ByteBuffer newData = PaletteTextureDecoder.decode(internalformat, (ByteBuffer) data, width, height);
			glTexImage2D(target, level, GL_RGBA, width, height, border, GL_RGBA, GL_UNSIGNED_BYTE, newData);
		} else {
			EGL10Impl.g3d.sync(() -> GL13.glCompressedTexImage2D(target, level, internalformat, width, height, border, imageSize, MemoryUtil.memAddress(data)));
		}
	}

	public synchronized void glCompressedTexSubImage2D(final int target, final int level, final int xOffset, final int yOffset, final int width, final int height, final int format, final int imageSize, final Buffer buffer) {
		EGL10Impl.g3d.sync(() -> GL13.glCompressedTexSubImage2D(target, level, xOffset, yOffset, width, height, format, imageSize, MemoryUtil.memAddress(buffer)));
	}

	public synchronized void glCopyTexImage2D(final int target, final int level, final int internalFormat, final int x, final int y, final int width, final int height, final int border) {
		EGL10Impl.g3d.sync(() -> GL11.glCopyTexImage2D(target, level, internalFormat, x, y, width, height, border));
	}

	public synchronized void glCopyTexSubImage2D(final int target, final int level, final int xOffset, final int yOffset, final int x, final int y, final int width, final int height) {
		EGL10Impl.g3d.sync(() -> GL11.glCopyTexSubImage2D(target, level, xOffset, yOffset, x, y, width, height));
	}

	public synchronized void glCullFace(final int mode) {
		EGL10Impl.g3d.async(() -> GL11.glCullFace(mode));
	}

	public synchronized void glDeleteTextures(final int count, final int[] textures, final int offset) {
		final IntBuffer intBuffer;
		(intBuffer = BufferUtils.createIntBuffer(count)).put(textures, offset, count);
		intBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glDeleteTextures(intBuffer));
	}

	public synchronized void glDeleteTextures(final int count, final IntBuffer intBuffer) {
		EGL10Impl.g3d.sync(() -> GL11.glDeleteTextures(intBuffer));
	}

	public synchronized void glDepthFunc(final int func) {
		EGL10Impl.g3d.async(() -> GL11.glDepthFunc(func));
	}

	public synchronized void glDepthMask(final boolean flag) {
		EGL10Impl.g3d.sync(() -> GL11.glDepthMask(flag));
	}

	public synchronized void glDepthRangef(final float near, final float far) {
		EGL10Impl.g3d.async(() -> GL11.glDepthRange((double) near, (double) far));
	}

	public synchronized void glDepthRangex(final int near, final int far) {
		EGL10Impl.g3d.async(() -> GL11.glDepthRange((double) (near / 65536.0f), (double) (far / 65536.0f)));
	}

	public synchronized void glDisable(final int capability) {
		if (capability == GL11.GL_LIGHTING) {
			GL10Impl.lightingStateTouched = true;
		} else if (capability == GL11.GL_FOG) {
			GL10Impl.fogStateTouched = true;
		}
		EGL10Impl.g3d.async(() -> GL11.glDisable(capability));
	}

	public synchronized void glDisableClientState(final int array) {
		EGL10Impl.g3d.async(() -> GL11.glDisableClientState(array));
	}

	public synchronized void glDrawArrays(final int mode, final int first, final int count) {
		EGL10Impl.g3d.sync(() -> GL11.glDrawArrays(mode, first, count));
	}

	public synchronized void glDrawElements(final int mode, final int count, final int type, final Buffer buffer) {
		EGL10Impl.g3d.sync(() -> GL11.glDrawElements(mode, count, type, MemoryUtil.memAddress(buffer)));
	}

	public synchronized void glEnable(final int capability) {
		if (capability == GL11.GL_LIGHTING) {
			GL10Impl.lightingStateTouched = true;
		} else if (capability == GL11.GL_FOG) {
			GL10Impl.fogStateTouched = true;
		}
		EGL10Impl.g3d.async(() -> GL11.glEnable(capability));
	}

	public synchronized void glEnableClientState(final int array) {
		EGL10Impl.g3d.async(() -> GL11.glEnableClientState(array));
	}

	public synchronized void glFinish() {
		EGL10Impl.g3d.sync(GL11::glFinish);
	}

	public synchronized void glFlush() {
		EGL10Impl.g3d.sync(GL11::glFlush);
	}

	public synchronized void glFogf(final int parameterName, final float parameter) {
		EGL10Impl.g3d.async(() -> GL11.glFogf(parameterName, parameter));
	}

	public synchronized void glFogfv(final int parameterName, final float[] parameters, final int offset) {
		final int parameterCount;
		final FloatBuffer floatBuffer;
		(floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getStateParameterCount(parameterName))).put(parameters, offset, parameterCount);
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glFogfv(parameterName, floatBuffer));
	}

	public synchronized void glFogfv(final int parameterName, final FloatBuffer floatBuffer) {
		EGL10Impl.g3d.sync(() -> GL11.glFogfv(parameterName, floatBuffer));
	}

	public synchronized void glFogx(final int parameterName, final int parameter) {
		EGL10Impl.g3d.async(() -> GL11.glFogi(parameterName, parameter));
	}

	public synchronized void glFogxv(final int parameterName, final int[] parameter, final int offset) {
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getStateParameterCount(parameterName));
		for (int i = 0; i < parameterCount; ++i) {
			floatBuffer.put(parameter[offset + i] / 65536.0f);
		}
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glFogfv(parameterName, floatBuffer));
	}

	public synchronized void glFogxv(final int parameterName, final IntBuffer intBuffer) {
		final int parameterCount = GLConfiguration.getStateParameterCount(parameterName);
		final int position = intBuffer.position();
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount);
		for (int i = 0; i < parameterCount; ++i) {
			floatBuffer.put(intBuffer.get(position + i) / 65536.0f);
		}
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glFogfv(parameterName, floatBuffer));
	}

	public synchronized void glFrontFace(final int mode) {
		EGL10Impl.g3d.async(() -> GL11.glFrontFace(mode));
	}

	public synchronized void glFrustumf(final float left, final float right, final float bottom, final float top, final float near, final float far) {
		EGL10Impl.g3d.async(() -> GL11.glFrustum((double) left, (double) right, (double) bottom, (double) top, (double) near, (double) far));
	}

	public synchronized void glFrustumx(final int left, final int right, final int bottom, final int top, final int near, final int far) {
		EGL10Impl.g3d.async(() -> this.glFrustumf(left / 65536.0f, right / 65536.0f, bottom / 65536.0f, top / 65536.0f, near / 65536.0f, far / 65536.0f));
	}

	public synchronized void glGenTextures(final int count, final int[] textures, final int offset) {
		final IntBuffer intBuffer = BufferUtils.createIntBuffer(count);
		EGL10Impl.g3d.sync(() -> GL11.glGenTextures(intBuffer));
		intBuffer.get(textures, offset, count);
	}

	public synchronized void glGenTextures(final int count, final IntBuffer intBuffer) {
		EGL10Impl.g3d.sync(() -> GL11.glGenTextures(intBuffer));
	}

	public synchronized void glGetBooleanv(final int parameterName, final boolean[] data, final int offset) {
		final int parameterCount = GLConfiguration.getStateParameterCount(parameterName);
		final ByteBuffer byteBuffer = BufferUtils.createByteBuffer(16);
		EGL10Impl.g3d.sync(() -> GL11.glGetBooleanv(parameterName, byteBuffer));
		for (int i = 0; i < parameterCount; ++i) {
			data[offset + i] = (byteBuffer.get(i) == 1);
		}
	}

	public synchronized void glGetBooleanv(final int parameterName, final IntBuffer intBuffer) {
		final int parameterCount = GLConfiguration.getStateParameterCount(parameterName);
		final ByteBuffer byteBuffer = BufferUtils.createByteBuffer(16);
		EGL10Impl.g3d.sync(() -> GL11.glGetBooleanv(parameterName, byteBuffer));
		for (int i = 0; i < parameterCount; ++i) {
			intBuffer.put(byteBuffer.get(i));
		}
	}

	public synchronized void glGetIntegerv(final int parameterName, final int[] data, final int offset) {
		final int parameterCount = GLConfiguration.getStateParameterCount(parameterName);
		final IntBuffer intBuffer = BufferUtils.createIntBuffer(16);
		EGL10Impl.g3d.sync(() -> GL11.glGetIntegerv(parameterName, intBuffer));
		intBuffer.get(data, offset, parameterCount);
	}

	public synchronized void glGetIntegerv(final int parameterName, final IntBuffer intBuffer) {
		final int parameterCount = GLConfiguration.getStateParameterCount(parameterName);
		final IntBuffer intBuffer2 = BufferUtils.createIntBuffer(16);
		EGL10Impl.g3d.sync(() -> GL11.glGetIntegerv(parameterName, intBuffer2));
		for (int i = 0; i < parameterCount; ++i) {
			intBuffer.put(intBuffer2.get(i));
		}
	}

	public synchronized int glGetError() {
		EGL10Impl.g3d.sync(() -> temp = GL11.glGetError());
		return (int) temp;
	}

	public synchronized String glGetString(final int name) {
		EGL10Impl.g3d.sync(() -> temp = GL11.glGetString(name));
		return (String) temp;
	}

	public synchronized void glHint(final int target, final int mode) {
		EGL10Impl.g3d.async(() -> GL11.glHint(target, mode));
	}

	public synchronized void glLightModelf(final int parameterName, final float parameter) {
		EGL10Impl.g3d.async(() -> GL11.glLightModelf(parameterName, parameter));
	}

	public synchronized void glLightModelfv(final int parameterName, final float[] parameters, final int offset) {
		final int parameterCount;
		final FloatBuffer floatBuffer;
		(floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getLightModelParameterCount(parameterName))).put(parameters, offset, parameterCount);
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glLightModelfv(parameterName, floatBuffer));
	}

	public synchronized void glLightModelfv(final int parameterName, final FloatBuffer floatBuffer) {
		EGL10Impl.g3d.sync(() -> GL11.glLightModelfv(parameterName, floatBuffer));
	}

	public synchronized void glLightModelx(final int parameterName, final int parameter) {
		EGL10Impl.g3d.async(() -> GL11.glLightModelf(parameterName, parameter / 65536.0f));
	}

	public synchronized void glLightModelxv(final int parameterName, final int[] parameter, final int offset) {
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getLightModelParameterCount(parameterName));
		for (int i = 0; i < parameterCount; ++i) {
			floatBuffer.put(parameter[offset + i] / 65536.0f);
		}
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glLightModelfv(parameterName, floatBuffer));
	}

	public synchronized void glLightModelxv(final int parameterName, final IntBuffer intBuffer) {
		final int parameterCount = GLConfiguration.getStateParameterCount(parameterName);
		final int position = intBuffer.position();
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount);
		for (int i = 0; i < parameterCount; ++i) {
			floatBuffer.put(intBuffer.get(position + i) / 65536.0f);
		}
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glLightModelfv(parameterName, floatBuffer));
	}

	public synchronized void glLightf(final int light, final int parameterName, final float parameter) {
		EGL10Impl.g3d.async(() -> GL11.glLightf(light, parameterName, parameter));
	}

	public synchronized void glLightfv(final int light, final int parameterName, final float[] parameters, final int offset) {
		final int parameterCount = GLConfiguration.getLightParameterCount(parameterName);
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(4);
		floatBuffer.put(parameters, offset, parameterCount);
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glLightfv(light, parameterName, floatBuffer));
	}

	public synchronized void glLightfv(final int light, final int parameterName, final FloatBuffer floatBuffer) {
		EGL10Impl.g3d.sync(() -> GL11.glLightfv(light, parameterName, floatBuffer));
	}

	public synchronized void glLightx(final int light, final int parameterName, final int parameter) {
		EGL10Impl.g3d.async(() -> GL11.glLightf(light, parameterName, parameter / 65536.0f));
	}

	public synchronized void glLightxv(final int light, final int parameterName, final int[] parameters, final int offset) {
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getLightParameterCount(parameterName));
		for (int i = 0; i < parameterCount; ++i) {
			floatBuffer.put(parameters[offset + i] / 65536.0f);
		}
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glLightfv(light, parameterName, floatBuffer));
	}

	public synchronized void glLightxv(final int light, final int parameterName, final IntBuffer intBuffer) {
		final int parameterCount = GLConfiguration.getStateParameterCount(parameterName);
		final int position = intBuffer.position();
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount);
		for (int i = 0; i < parameterCount; ++i) {
			floatBuffer.put(intBuffer.get(position + i) / 65536.0f);
		}
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glLightfv(light, parameterName, floatBuffer));
	}

	public synchronized void glLineWidth(final float width) {
		EGL10Impl.g3d.async(() -> GL11.glLineWidth(width));
	}

	public synchronized void glLineWidthx(final int width) {
		EGL10Impl.g3d.async(() -> GL11.glLineWidth(width / 65536.0f));
	}

	public synchronized void glLoadIdentity() {
		EGL10Impl.g3d.async(GL11::glLoadIdentity);
	}

	public synchronized void glLoadMatrixf(final float[] matrix, final int offset) {
		final FloatBuffer floatBuffer;
		(floatBuffer = BufferUtils.createFloatBuffer(16)).put(matrix, offset, 16);
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glLoadMatrixf(floatBuffer));
	}

	public synchronized void glLoadMatrixf(final FloatBuffer floatBuffer) {
		EGL10Impl.g3d.sync(() -> GL11.glLoadMatrixf(floatBuffer));
	}

	public synchronized void glLoadMatrixx(final int[] matrix, final int offset) {
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(16);
		for (int i = 0; i < 16; ++i) {
			floatBuffer.put(matrix[offset + i] / 65536.0f);
		}
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glLoadMatrixf(floatBuffer));
	}

	public synchronized void glLoadMatrixx(final IntBuffer intBuffer) {
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(16);
		for (int i = 0; i < 16; ++i) {
			floatBuffer.put(intBuffer.get() / 65536.0f);
		}
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glLoadMatrixf(floatBuffer));
	}

	public synchronized void glLogicOp(final int operation) {
		EGL10Impl.g3d.async(() -> GL11.glLogicOp(operation)) ;
	}

	public synchronized void glMaterialf(final int face, final int parameterName, final float parameter) {
		EGL10Impl.g3d.async(() -> GL11.glMaterialf(face, parameterName, parameter));
	}

	public synchronized void glMaterialfv(final int face, final int parameterName, final float[] parameters, final int offset) {
		final int parameterCount;
		final FloatBuffer floatBuffer;
		(floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getMaterialParameterCount(parameterName))).put(parameters, offset, parameterCount);
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glMaterialfv(face, parameterName, floatBuffer));
	}

	public synchronized void glMaterialfv(final int face, final int parameterName, final FloatBuffer floatBuffer) {
		EGL10Impl.g3d.sync(() -> GL11.glMaterialfv(face, parameterName, floatBuffer));
	}

	public synchronized void glMaterialx(final int face, final int parameterName, final int parameter) {
		EGL10Impl.g3d.async(() -> GL11.glMaterialf(face, parameterName, parameter / 65536.0f));
	}

	public synchronized void glMaterialxv(final int face, final int parameterName, final int[] parameter, final int offset) {
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getMaterialParameterCount(parameterName));
		for (int i = 0; i < parameterCount; ++i) {
			floatBuffer.put(parameter[offset + i] / 65536.0f);
		}
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glMaterialfv(face, parameterName, floatBuffer));
	}

	public synchronized void glMaterialxv(final int face, final int parameterName, final IntBuffer intBuffer) {
		final int parameterCount = GLConfiguration.getStateParameterCount(parameterName);
		final int position = intBuffer.position();
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount);
		for (int i = 0; i < parameterCount; ++i) {
			floatBuffer.put(intBuffer.get(position + i) / 65536.0f);
		}
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glMaterialfv(face, parameterName, floatBuffer));
	}

	public synchronized void glMatrixMode(final int matrixMode) {
		EGL10Impl.g3d.async(() -> GL11.glMatrixMode(GL10Impl.matrixMode = matrixMode));
	}

	public synchronized void glMultMatrixf(final float[] matrix, final int offset) {
		final FloatBuffer floatBuffer;
		(floatBuffer = BufferUtils.createFloatBuffer(16)).put(matrix, offset, 16);
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glMultMatrixf(floatBuffer));
	}

	public synchronized void glMultMatrixf(final FloatBuffer floatBuffer) {
		EGL10Impl.g3d.sync(() -> GL11.glMultMatrixf(floatBuffer));
	}

	public synchronized void glMultMatrixx(final int[] matrix, final int offset) {
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(16);
		for (int i = 0; i < 16; ++i) {
			floatBuffer.put(matrix[i] / 65536.0f);
		}
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glMultMatrixf(floatBuffer));
	}

	public synchronized void glMultMatrixx(final IntBuffer intBuffer) {
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(16);
		for (int i = 0; i < 16; ++i) {
			floatBuffer.put(intBuffer.get() / 65536.0f);
		}
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glMultMatrixf(floatBuffer));
	}

	public synchronized void glMultiTexCoord4f(final int target, final float s, final float t, final float r, final float q) {
		EGL10Impl.g3d.async(() -> GL13.glMultiTexCoord4f(target, s, t, r, q));
	}

	public synchronized void glMultiTexCoord4x(final int texture, final int s, final int t, final int r, final int q) {
		EGL10Impl.g3d.async(() -> this.glMultiTexCoord4f(texture, s / 65536.0f, t / 65536.0f, r / 65536.0f, q / 65536.0f));
	}

	public synchronized void glNormal3f(final float nx, final float ny, final float nz) {
		EGL10Impl.g3d.async(() -> GL11.glNormal3f(nx, ny, nz));
	}

	public synchronized void glNormal3x(final int nx, final int ny, final int nz) {
		EGL10Impl.g3d.async(() -> GL11.glNormal3f(nx / 65536.0f, ny / 65536.0f, nz / 65536.0f));
	}

	public synchronized void glNormalPointer(final int type, final int stride, final Buffer buffer) {
		EGL10Impl.g3d.sync(() -> GL11.glNormalPointer(type, stride, MemoryUtil.memAddress(buffer)));
	}

	public synchronized void glOrthof(final float left, final float right, final float bottom, final float top, final float near, final float far) {
		EGL10Impl.g3d.async(() -> GL11.glOrtho((double) left, (double) right, (double) bottom, (double) top, (double) near, (double) far));
	}

	public synchronized void glOrthox(final int left, final int right, final int bottom, final int top, final int near, final int far) {
		EGL10Impl.g3d.async(() -> this.glOrthof(left / 65536.0f, right / 65536.0f, bottom / 65536.0f, top / 65536.0f, near / 65536.0f, far / 65536.0f));
	}

	public synchronized void glPixelStorei(final int parameterName, final int parameter) {
		EGL10Impl.g3d.async(() -> GL11.glPixelStorei(parameterName, parameter));
	}

	public synchronized void glPointParameterf(final int parameterName, final float parameter) {
		EGL10Impl.g3d.async(() -> GL14.glPointParameterf(parameterName, parameter));
	}

	public synchronized void glPointParameterfv(final int parameterName, final float[] parameters, final int offset) {
		final int parameterCount;
		final FloatBuffer floatBuffer;
		(floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getPointParameterCount(parameterName))).put(parameters, offset, parameterCount);
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL14.glPointParameterfv(parameterName, floatBuffer));
	}

	public synchronized void glPointParameterfv(final int parameterName, final FloatBuffer floatBuffer) {
		EGL10Impl.g3d.sync(() -> GL14.glPointParameterfv(parameterName, floatBuffer));
	}

	public synchronized void glPointParameterx(final int parameterName, final int parameter) {
		EGL10Impl.g3d.async(() -> GL14.glPointParameteri(parameterName, parameter));
	}

	public synchronized void glPointParameterxv(final int parameterName, final int[] parameters, final int offset) {
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getPointParameterCount(parameterName));
		for (int i = 0; i < parameterCount; ++i) {
			floatBuffer.put(parameters[offset + i] / 65536.0f);
		}
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL14.glPointParameterfv(parameterName, floatBuffer));
	}

	public synchronized void glPointParameterxv(final int parameterName, final IntBuffer intBuffer) {
		final int parameterCount = GLConfiguration.getPointParameterCount(parameterName);
		final int position = intBuffer.position();
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount);
		for (int i = 0; i < parameterCount; ++i) {
			floatBuffer.put(intBuffer.get(position + i) / 65536.0f);
		}
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL14.glPointParameterfv(parameterName, floatBuffer));
	}

	public synchronized void glPointSize(final float size) {
		EGL10Impl.g3d.async(() -> GL11.glPointSize(size));
	}

	public synchronized void glPointSizex(final int size) {
		EGL10Impl.g3d.async(() -> GL11.glPointSize(size / 65536.0f));
	}

	public synchronized void glPolygonOffset(final float factor, final float units) {
		EGL10Impl.g3d.async(() -> GL11.glPolygonOffset(factor, units));
	}

	public synchronized void glPolygonOffsetx(final int factor, final int units) {
		EGL10Impl.g3d.async(() -> GL11.glPolygonOffset(factor / 65536.0f, units / 65536.0f));
	}

	public synchronized void glPopMatrix() {
		EGL10Impl.g3d.async(GL11::glPopMatrix);
	}

	public synchronized void glPushMatrix() {
		EGL10Impl.g3d.async(GL11::glPushMatrix);
	}

	public synchronized void glReadPixels(final int x, final int y, final int width, final int height, final int format, final int type, final Buffer buffer) {
		if (buffer instanceof ByteBuffer) {
			EGL10Impl.g3d.sync(() -> GL11.glReadPixels(x, y, width, height, format, type, (ByteBuffer) buffer));
			return;
		}
		if (buffer instanceof ShortBuffer) {
			EGL10Impl.g3d.sync(() -> GL11.glReadPixels(x, y, width, height, format, type, (ShortBuffer) buffer));
			return;
		}
		if (buffer instanceof IntBuffer) {
			EGL10Impl.g3d.sync(() -> GL11.glReadPixels(x, y, width, height, format, type, (IntBuffer) buffer));
			return;
		}
		if (buffer instanceof FloatBuffer) {
			EGL10Impl.g3d.sync(() -> GL11.glReadPixels(x, y, width, height, format, type, (FloatBuffer) buffer));
		}
	}

	public synchronized void glRotatef(final float angle, final float x, final float y, final float z) {
		EGL10Impl.g3d.async(() -> GL11.glRotatef(angle, x, y, z));
	}

	public synchronized void glRotatex(final int angle, final int x, final int y, final int z) {
		EGL10Impl.g3d.async(() -> GL11.glRotatef(angle / 65536.0f, x / 65536.0f, y / 65536.0f, z / 65536.0f));
	}

	public synchronized void glSampleCoverage(final float value, final boolean invert) {
		EGL10Impl.g3d.async(() -> GL13.glSampleCoverage(value, invert));
	}

	public synchronized void glSampleCoveragex(final int value, final boolean invert) {
		EGL10Impl.g3d.async(() -> GL13.glSampleCoverage(value / 65536.0f, invert));
	}

	public synchronized void glScalef(final float x, final float y, final float z) {
		EGL10Impl.g3d.async(() -> GL11.glScalef(x, y, z));
	}

	public synchronized void glScalex(final int x, final int y, final int z) {
		EGL10Impl.g3d.async(() -> GL11.glScalef(x / 65536.0f, y / 65536.0f, z / 65536.0f));
	}

	public synchronized void glScissor(final int x, final int y, final int width, final int height) {
		EGL10Impl.g3d.async(() -> GL11.glScissor(x, y, width, height));
	}

	public synchronized void glShadeModel(final int mode) {
		EGL10Impl.g3d.async(() -> GL11.glShadeModel(mode));
	}

	public synchronized void glStencilFunc(final int func, final int reference, final int mask) {
		EGL10Impl.g3d.async(() -> GL11.glStencilFunc(func, reference, mask));
	}

	public synchronized void glStencilMask(final int mask) {
		EGL10Impl.g3d.async(() -> GL11.glStencilMask(mask));
	}

	public synchronized void glStencilOp(final int fail, final int depthFail, final int depthPass) {
		EGL10Impl.g3d.async(() -> GL11.glStencilOp(fail, depthFail, depthPass));
	}

	public synchronized void glTexCoordPointer(final int size, final int type, final int stride, final Buffer buffer) {
		EGL10Impl.g3d.sync(() -> GL11.glTexCoordPointer(size, type, stride, MemoryUtil.memAddress(buffer)));
	}

	public synchronized void glTexEnvi(final int target, final int parameterName, final int parameter) {
		EGL10Impl.g3d.async(() -> GL11.glTexEnvi(target, parameterName, parameter));
	}

	public synchronized void glTexEnviv(final int target, final int parameterName, final int[] parameters, final int offset) {
		final int parameterCount;
		final IntBuffer intBuffer;
		(intBuffer = BufferUtils.createIntBuffer(parameterCount = GLConfiguration.getTexEnvParameterCount(parameterName))).put(parameters, offset, parameterCount);
		intBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glTexEnviv(target, parameterName, intBuffer));
	}

	public synchronized void glTexEnviv(final int target, final int parameterName, final IntBuffer intBuffer) {
		EGL10Impl.g3d.sync(() -> GL11.glTexEnviv(target, parameterName, intBuffer));
	}

	public synchronized void glTexEnvf(final int target, final int parameterName, final float parameter) {
		EGL10Impl.g3d.async(() -> GL11.glTexEnvf(target, parameterName, parameter));
	}

	public synchronized void glTexEnvfv(final int target, final int parameterName, final float[] parameters, final int offset) {
		final int parameterCount;
		final FloatBuffer floatBuffer;
		(floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getTexEnvParameterCount(parameterName))).put(parameters, offset, parameterCount);
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glTexEnvfv(target, parameterName, floatBuffer));
	}

	public synchronized void glTexEnvfv(final int target, final int parameterName, final FloatBuffer floatBuffer) {
		EGL10Impl.g3d.sync(() -> GL11.glTexEnvfv(target, parameterName, floatBuffer));
	}

	public synchronized void glTexEnvx(final int target, final int parameterName, final int parameter) {
		this.glTexEnvi(target, parameterName, parameter);
	}

	public synchronized void glTexEnvxv(final int target, final int parameterName, final int[] parameters, final int offset) {
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getTexEnvParameterCount(parameterName));
		for (int i = 0; i < parameterCount; ++i) {
			floatBuffer.put(parameters[offset + i] / 65536.0f);
		}
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glTexEnvfv(target, parameterName, floatBuffer));
	}

	public synchronized void glTexEnvxv(final int target, final int parameterName, final IntBuffer intBuffer) {
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getTexEnvParameterCount(parameterName));
		for (int i = 0; i < parameterCount; ++i) {
			floatBuffer.put(intBuffer.get() / 65536.0f);
		}
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glTexEnvfv(target, parameterName, floatBuffer));
	}

	public synchronized void glTexImage2D(final int target, final int level, final int internalFormat, final int width, final int height, final int border, final int format, final int type, final Buffer buffer) {
		if (buffer instanceof ByteBuffer) {
			EGL10Impl.g3d.sync(() -> GL11.glTexImage2D(target, level, internalFormat, width, height, border, format, type, (ByteBuffer) buffer));
			return;
		}
		if (buffer instanceof ShortBuffer) {
			EGL10Impl.g3d.sync(() -> GL11.glTexImage2D(target, level, internalFormat, width, height, border, format, type, (ShortBuffer) buffer));
			return;
		}
		if (buffer instanceof IntBuffer) {
			EGL10Impl.g3d.sync(() -> GL11.glTexImage2D(target, level, internalFormat, width, height, border, format, type, (IntBuffer) buffer));
			return;
		}
		if (buffer instanceof FloatBuffer) {
			EGL10Impl.g3d.sync(() -> GL11.glTexImage2D(target, level, internalFormat, width, height, border, format, type, (FloatBuffer) buffer));
			return;
		}
		if (buffer instanceof DoubleBuffer) {
			EGL10Impl.g3d.sync(() -> GL11.glTexImage2D(target, level, internalFormat, width, height, border, format, type, (DoubleBuffer) buffer));
			return;
		}
	}

	public synchronized void glTexParameterf(final int target, final int parameterName, final float parameter) {
		EGL10Impl.g3d.async(() -> GL11.glTexParameterf(target, parameterName, parameter));
	}

	public synchronized void glTexParameterx(final int target, final int parameterName, final int parameter) {
		this.glTexParameterf(target, parameterName, parameter);
	}

	public synchronized void glTexParameterfv(final int target, final int parameterName, final float[] parameters, final int offset) {
		final int parameterCount;
		final FloatBuffer floatBuffer;
		(floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getTexParameterCount(parameterName))).put(parameters, offset, parameterCount);
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glTexParameterfv(target, parameterName, floatBuffer));
	}

	public synchronized void glTexParameterfv(final int target, final int parameterName, final FloatBuffer floatBuffer) {
		EGL10Impl.g3d.sync(() -> GL11.glTexParameterfv(target, parameterName, floatBuffer));
	}

	public synchronized void glTexParameteri(final int target, final int parameterName, final int parameter) {
		EGL10Impl.g3d.async(() -> GL11.glTexParameteri(target, parameterName, parameter));
	}

	public synchronized void glTexParameteriv(final int target, final int parameterName, final int[] parameters, final int offset) {
		final int parameterCount;
		final IntBuffer intBuffer;
		(intBuffer = BufferUtils.createIntBuffer(parameterCount = GLConfiguration.getTexParameterCount(parameterName))).put(parameters, offset, parameterCount);
		intBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glTexParameteriv(target, parameterName, intBuffer));
	}

	public synchronized void glTexParameteriv(final int target, final int parameterName, final IntBuffer intBuffer) {
		EGL10Impl.g3d.sync(() -> GL11.glTexParameteriv(target, parameterName, intBuffer));
	}

	public synchronized void glTexParameterxv(final int target, final int parameterName, final int[] parameters, final int offset) {
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getTexParameterCount(parameterName));
		for (int i = 0; i < parameterCount; ++i) {
			floatBuffer.put(parameters[offset + i] / 65536.0f);
		}
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glTexParameterfv(target, parameterName, floatBuffer));
	}

	public synchronized void glTexParameterxv(final int target, final int parameterName, final IntBuffer intBuffer) {
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getTexParameterCount(parameterName));
		for (int i = 0; i < parameterCount; ++i) {
			floatBuffer.put(intBuffer.get() / 65536.0f);
		}
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glTexParameterfv(target, parameterName, floatBuffer));
	}

	public synchronized void glTexSubImage2D(final int target, final int level, final int xOffset, final int yOffset, final int width, final int height, final int format, final int type, final Buffer buffer) {
		if (buffer instanceof ByteBuffer) {
			EGL10Impl.g3d.sync(() -> GL11.glTexSubImage2D(target, level, xOffset, yOffset, width, height, format, type, (ByteBuffer) buffer));
			return;
		}
		if (buffer instanceof ShortBuffer) {
			EGL10Impl.g3d.sync(() -> GL11.glTexSubImage2D(target, level, xOffset, yOffset, width, height, format, type, (ShortBuffer) buffer));
			return;
		}
		if (buffer instanceof IntBuffer) {
			EGL10Impl.g3d.sync(() -> GL11.glTexSubImage2D(target, level, xOffset, yOffset, width, height, format, type, (IntBuffer) buffer));
		}
	}

	public synchronized void glTranslatef(final float x, final float y, final float z) {
		EGL10Impl.g3d.async(() -> GL11.glTranslatef(x, y, z));
	}

	public synchronized void glTranslatex(final int x, final int y, final int z) {
		EGL10Impl.g3d.async(() -> GL11.glTranslatef(x / 65536.0f, y / 65536.0f, z / 65536.0f));
	}

	public synchronized void glVertexPointer(final int size, final int type, final int stride, final Buffer buffer) {
		EGL10Impl.g3d.sync(() -> GL11.glVertexPointer(size, type, stride, MemoryUtil.memAddress(buffer)));
	}

	public synchronized void glViewport(final int x, final int y, final int width, final int height) {
		EGL10Impl.g3d.async(() -> GL11.glViewport(x, y, width, height));
	}

	public synchronized int glQueryMatrixxOES(final int[] mantissa, final int mantissaOffset, final int[] exponent, final int exponentOffset) {
		System.out.println("GL10Ext.glQueryMatrixxOES is not implemented.");
		return 0;
	}

	public GL10Impl(final EGLContext eglContext) {
		super();
		this.eglContext = null;
		this.eglContext = eglContext;
	}

	static {
		EGLContext.getEGL();
		GL10Impl.threadToContext = new Hashtable();
		GL10Impl.contextToThread = new Hashtable();
		GL10Impl.displayThread = new Hashtable();
		GL10Impl.readSurfaceThread = new Hashtable();
		GL10Impl.drawSurfaceThread = new Hashtable();
	}
}
