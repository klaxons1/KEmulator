package emulator.graphics3D.egl;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.*;
import org.lwjgl.system.MemoryUtil;

import javax.microedition.khronos.egl.EGLContext;
import javax.microedition.khronos.opengles.GL11Ext;
import javax.microedition.khronos.opengles.GL11ExtensionPack;
import java.nio.*;

/**
 * GL11
 */
public final class GL11Impl extends GL10Impl implements javax.microedition.khronos.opengles.GL11, GL11Ext, GL11ExtensionPack {
	private boolean oesMatrixPaletteEnabled = false;
	private boolean oesMatrixIndexArrayEnabled = false;
	private boolean oesWeightArrayEnabled = false;

	private Buffer oesMatrixIndexBuffer = null;
	private int oesMatrixIndexSize;
	private int oesMatrixIndexType;
	private int oesMatrixIndexStride;
	private int oesMatrixIndexOffset;
	private boolean oesMatrixIndexIsOffset = false;

	private Buffer oesWeightBuffer;
	private int oesWeightSize;
	private int oesWeightType;
	private int oesWeightStride;
	private int oesWeightOffset;
	private boolean oesWeightIsOffset;

	private final float[][] paletteMatrices = new float[32][16];
	private int currentPaletteMatrix = 0;

	protected int vertexSize;
	protected int vertexType;
	protected int vertexStride;
	protected int vertexOffset;
	protected boolean vertexIsOffset;
	protected FloatBuffer vertexBuffer;

	protected boolean normalArrayEnabled;
	protected int normalType;
	protected int normalStride;
	protected Buffer normalBuffer;
	protected boolean normalIsOffset;
	protected int normalOffset;

	public final synchronized boolean glIsBuffer(final int buffer) {
		EGL10Impl.g3d.sync(() -> temp = GL15.glIsBuffer(buffer));
		return (boolean) temp;
	}

	public final synchronized boolean glIsEnabled(final int capability) {
		EGL10Impl.g3d.sync(() -> temp = GL11.glIsEnabled(capability));
		return (boolean) temp;
	}

	public final synchronized boolean glIsTexture(final int texture) {
		EGL10Impl.g3d.sync(() -> temp = GL11.glIsTexture(texture));
		return (boolean) temp;
	}

	public final synchronized void glGenBuffers(final int count, final int[] buffers, final int offset) {
		final IntBuffer intBuffer = BufferUtils.createIntBuffer(count);
		EGL10Impl.g3d.sync(() -> GL15.glGenBuffers(intBuffer));
		intBuffer.get(buffers, offset, count);
	}

	public final synchronized void glGenBuffers(final int count, final IntBuffer intBuffer) {
		EGL10Impl.g3d.sync(() -> GL15.glGenBuffers(intBuffer));
	}

	public final synchronized void glDeleteBuffers(final int count, final int[] buffers, final int offset) {
		final IntBuffer intBuffer;
		(intBuffer = BufferUtils.createIntBuffer(count)).put(buffers, offset, count);
		intBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL15.glDeleteBuffers(intBuffer));
	}

	public final synchronized void glDeleteBuffers(final int count, final IntBuffer intBuffer) {
		EGL10Impl.g3d.sync(() -> GL15.glDeleteBuffers(intBuffer));
	}

	public final synchronized void glBindBuffer(final int target, final int buffer) {
		EGL10Impl.g3d.sync(() -> GL15.glBindBuffer(target, buffer));
	}

	public final synchronized void glBufferData(final int target, final int size, final Buffer buffer, final int usage) {
		if (buffer instanceof ByteBuffer) {
			EGL10Impl.g3d.sync(() -> GL15.glBufferData(target, (ByteBuffer) buffer, usage));
			return;
		}
		if (buffer instanceof ShortBuffer) {
			EGL10Impl.g3d.sync(() -> GL15.glBufferData(target, (ShortBuffer) buffer, usage));
			return;
		}
		if (buffer instanceof IntBuffer) {
			EGL10Impl.g3d.sync(() -> GL15.glBufferData(target, (IntBuffer) buffer, usage));
			return;
		}
		if (buffer instanceof FloatBuffer) {
			EGL10Impl.g3d.sync(() -> GL15.glBufferData(target, (FloatBuffer) buffer, usage));
		}
	}

	public final synchronized void glBufferSubData(final int target, final int offset, final int size, final Buffer buffer) {
		if (buffer instanceof ByteBuffer) {
			EGL10Impl.g3d.sync(() -> GL15.glBufferSubData(target, (long) offset, (ByteBuffer) buffer));
			return;
		}
		if (buffer instanceof ShortBuffer) {
			EGL10Impl.g3d.sync(() -> GL15.glBufferSubData(target, (long) offset, (ShortBuffer) buffer));
			return;
		}
		if (buffer instanceof IntBuffer) {
			EGL10Impl.g3d.sync(() -> GL15.glBufferSubData(target, (long) offset, (IntBuffer) buffer));
			return;
		}
		if (buffer instanceof FloatBuffer) {
			EGL10Impl.g3d.sync(() -> GL15.glBufferSubData(target, (long) offset, (FloatBuffer) buffer));
		}
	}

	public final synchronized void glGetBufferParameteriv(final int target, final int parameterName, final int[] parameters, final int offset) {
		final IntBuffer intBuffer;
		(intBuffer = BufferUtils.createIntBuffer(parameterName)).put(parameters, offset, GLConfiguration.getBufferParameterCount());
		intBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL15.glGetBufferParameteriv(target, parameterName, intBuffer));
	}

	public final synchronized void glGetBufferParameteriv(final int target, final int parameterName, final IntBuffer intBuffer) {
		EGL10Impl.g3d.sync(() -> GL15.glGetBufferParameteriv(target, parameterName, intBuffer));
	}

	public final synchronized void glColorPointer(final int size, final int type, final int stride, final int offset) {
		EGL10Impl.g3d.sync(() -> GL11.glColorPointer(size, type, stride, (long) offset));
	}

	public final synchronized void glNormalPointer(final int type, final int stride, final Buffer pointer) {
		this.normalType = type;
		this.normalStride = stride;
		this.normalBuffer = pointer;
		this.normalIsOffset = false;
		EGL10Impl.g3d.sync(() -> GL11.glNormalPointer(type, stride, MemoryUtil.memAddress(pointer)));
	}

	public final synchronized void glNormalPointer(final int type, final int stride, final int offset) {
		this.normalType = type;
		this.normalStride = stride;
		this.normalOffset = offset;
		this.normalIsOffset = true;
		this.normalBuffer = null; // VBO-backed
		EGL10Impl.g3d.sync(() -> GL11.glNormalPointer(type, stride, offset));
	}

	public final synchronized void glTexCoordPointer(final int size, final int type, final int stride, final int offset) {
		EGL10Impl.g3d.sync(() -> GL11.glTexCoordPointer(size, type, stride, (long) offset));
	}

	// Override glVertexPointer to capture client-side vertex array state for software skinning
	public synchronized void glVertexPointer(final int size, final int type, final int stride, final Buffer pointer) {
		// store only client-side float arrays for now
		this.vertexSize = size;
		this.vertexType = type;
		this.vertexStride = stride;
		this.vertexIsOffset = false;
		if (pointer instanceof FloatBuffer) {
			this.vertexBuffer = ((FloatBuffer) pointer);
		} else {
			// unsupported client-side type for skinning; null out so we fall back to GL
			this.vertexBuffer = null;
		}
		EGL10Impl.g3d.sync(() -> GL11.glVertexPointer(size, type, stride, MemoryUtil.memAddress(pointer)));
	}

	public synchronized void glVertexPointer(final int size, final int type, final int stride, final int pointerOffset) {
		// VBO-backed vertex pointer; we mark as offset (unsupported for software path unless we read back)
		this.vertexSize = size;
		this.vertexType = type;
		this.vertexStride = stride;
		this.vertexOffset = pointerOffset;
		this.vertexIsOffset = true;
		this.vertexBuffer = null;
		EGL10Impl.g3d.sync(() -> GL11.glVertexPointer(size, type, stride, pointerOffset));
	}

	public final synchronized void glClipPlanef(final int plane, final float[] equation, final int offset) {
		final DoubleBuffer doubleBuffer;
		(doubleBuffer = BufferUtils.createDoubleBuffer(4)).put(equation[offset]);
		doubleBuffer.put(equation[offset + 1]);
		doubleBuffer.put(equation[offset + 2]);
		doubleBuffer.put(equation[offset + 3]);
		doubleBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glClipPlane(plane, doubleBuffer));
	}

	public final synchronized void glClipPlanef(final int plane, final FloatBuffer floatBuffer) {
		final DoubleBuffer doubleBuffer;
		(doubleBuffer = BufferUtils.createDoubleBuffer(4)).put(floatBuffer.get());
		doubleBuffer.put(floatBuffer.get());
		doubleBuffer.put(floatBuffer.get());
		doubleBuffer.put(floatBuffer.get());
		doubleBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glClipPlane(plane, doubleBuffer));
	}

	public final synchronized void glClipPlanex(final int plane, final int[] equation, final int offset) {
		final DoubleBuffer doubleBuffer;
		(doubleBuffer = BufferUtils.createDoubleBuffer(4)).put(equation[offset] / 65536.0f);
		doubleBuffer.put(equation[offset + 1] / 65536.0f);
		doubleBuffer.put(equation[offset + 2] / 65536.0f);
		doubleBuffer.put(equation[offset + 3] / 65536.0f);
		doubleBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glClipPlane(plane, doubleBuffer));
	}

	public final synchronized void glClipPlanex(final int plane, final IntBuffer intBuffer) {
		final DoubleBuffer doubleBuffer;
		(doubleBuffer = BufferUtils.createDoubleBuffer(4)).put(intBuffer.get() / 65536.0f);
		doubleBuffer.put(intBuffer.get() / 65536.0f);
		doubleBuffer.put(intBuffer.get() / 65536.0f);
		doubleBuffer.put(intBuffer.get() / 65536.0f);
		doubleBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glClipPlane(plane, doubleBuffer));
	}

	public final synchronized void glGetClipPlanef(final int plane, final float[] equation, final int offset) {
		final DoubleBuffer doubleBuffer = BufferUtils.createDoubleBuffer(4);
		EGL10Impl.g3d.sync(() -> GL11.glGetClipPlane(plane, doubleBuffer));
		equation[offset] = (float) doubleBuffer.get(0);
		equation[offset + 1] = (float) doubleBuffer.get(1);
		equation[offset + 2] = (float) doubleBuffer.get(2);
		equation[offset + 3] = (float) doubleBuffer.get(3);
	}

	public final synchronized void glGetClipPlanef(final int plane, final FloatBuffer floatBuffer) {
		final DoubleBuffer doubleBuffer = BufferUtils.createDoubleBuffer(4);
		EGL10Impl.g3d.sync(() -> GL11.glGetClipPlane(plane, doubleBuffer));
		floatBuffer.put((float) doubleBuffer.get(0));
		floatBuffer.put((float) doubleBuffer.get(1));
		floatBuffer.put((float) doubleBuffer.get(2));
		floatBuffer.put((float) doubleBuffer.get(3));
	}

	public final synchronized void glGetClipPlanex(final int plane, final int[] equation, final int offset) {
		final DoubleBuffer doubleBuffer = BufferUtils.createDoubleBuffer(4);
		EGL10Impl.g3d.sync(() -> GL11.glGetClipPlane(plane, doubleBuffer));
		equation[offset] = (int) (doubleBuffer.get(0) * 65536.0);
		equation[offset + 1] = (int) (doubleBuffer.get(1) * 65536.0);
		equation[offset + 2] = (int) (doubleBuffer.get(2) * 65536.0);
		equation[offset + 3] = (int) (doubleBuffer.get(3) * 65536.0);
	}

	public final synchronized void glGetClipPlanex(final int plane, final IntBuffer intBuffer) {
		final DoubleBuffer doubleBuffer = BufferUtils.createDoubleBuffer(4);
		EGL10Impl.g3d.sync(() -> GL11.glGetClipPlane(plane, doubleBuffer));
		intBuffer.put((int) (doubleBuffer.get(0) * 65536.0));
		intBuffer.put((int) (doubleBuffer.get(1) * 65536.0));
		intBuffer.put((int) (doubleBuffer.get(2) * 65536.0));
		intBuffer.put((int) (doubleBuffer.get(3) * 65536.0));
	}

	public final synchronized void glGetFixedv(final int parameterName, final int[] data, final int offset) {
		final int parameterCount = GLConfiguration.getStateParameterCount(parameterName);
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(16);
		EGL10Impl.g3d.sync(() -> GL11.glGetFloatv(parameterName, floatBuffer));
		for (int i = 0; i < parameterCount; ++i) {
			data[offset + i] = (int) (floatBuffer.get(i) * 65536.0f);
		}
	}

	public final synchronized void glGetFixedv(final int parameterName, final IntBuffer intBuffer) {
		final int parameterCount = GLConfiguration.getStateParameterCount(parameterName);
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(16);
		EGL10Impl.g3d.sync(() -> GL11.glGetFloatv(parameterName, floatBuffer));
		for (int i = 0; i < parameterCount; ++i) {
			intBuffer.put((int) (floatBuffer.get(i) * 65536.0f));
		}
	}

	public final synchronized void glGetFloatv(final int parameterName, final float[] data, final int offset) {
		final int parameterCount = GLConfiguration.getStateParameterCount(parameterName);
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(16);
		EGL10Impl.g3d.sync(() -> GL11.glGetFloatv(parameterName, floatBuffer));
		for (int i = 0; i < parameterCount; ++i) {
			data[offset + i] = floatBuffer.get(i);
		}
	}

	public final synchronized void glGetFloatv(final int parameterName, final FloatBuffer floatBuffer) {
		final int parameterCount = GLConfiguration.getStateParameterCount(parameterName);
		final FloatBuffer floatBuffer2 = BufferUtils.createFloatBuffer(16);
		EGL10Impl.g3d.sync(() -> GL11.glGetFloatv(parameterName, floatBuffer2));
		for (int i = 0; i < parameterCount; ++i) {
			floatBuffer.put(floatBuffer2.get(i));
		}
	}

	public final synchronized void glGetLightfv(final int light, final int parameterName, final float[] parameters, final int offset) {
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getStateParameterCount(parameterName));
		EGL10Impl.g3d.sync(() -> GL11.glGetLightfv(light, parameterName, floatBuffer));
		for (int i = 0; i < parameterCount; ++i) {
			parameters[offset + i] = floatBuffer.get(i);
		}
	}

	public final synchronized void glGetLightfv(final int light, final int parameterName, final FloatBuffer floatBuffer) {
		EGL10Impl.g3d.sync(() -> GL11.glGetLightfv(light, parameterName, floatBuffer));
	}

	public final synchronized void glGetLightxv(final int light, final int parameterName, final int[] parameters, final int offset) {
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getStateParameterCount(parameterName));
		EGL10Impl.g3d.sync(() -> GL11.glGetLightfv(light, parameterName, floatBuffer));
		for (int i = 0; i < parameterCount; ++i) {
			parameters[offset + i] = (int) (floatBuffer.get(i) * 65536.0f);
		}
	}

	public final synchronized void glGetLightxv(final int light, final int parameterName, final IntBuffer intBuffer) {
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getStateParameterCount(parameterName));
		EGL10Impl.g3d.sync(() -> GL11.glGetLightfv(light, parameterName, floatBuffer));
		for (int i = 0; i < parameterCount; ++i) {
			intBuffer.put((int) (floatBuffer.get(i) * 65536.0f));
		}
	}

	public final synchronized void glGetMaterialfv(final int face, final int parameterName, final float[] parameters, final int offset) {
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getStateParameterCount(parameterName));
		EGL10Impl.g3d.sync(() -> GL11.glGetMaterialfv(face, parameterName, floatBuffer));
		for (int i = 0; i < parameterCount; ++i) {
			parameters[offset + i] = floatBuffer.get(i);
		}
	}

	public final synchronized void glGetMaterialfv(final int face, final int parameterName, final FloatBuffer floatBuffer) {
		EGL10Impl.g3d.sync(() -> GL11.glGetMaterialfv(face, parameterName, floatBuffer));
	}

	public final synchronized void glGetMaterialxv(final int face, final int parameterName, final int[] parameters, final int offset) {
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getStateParameterCount(parameterName));
		EGL10Impl.g3d.sync(() -> GL11.glGetMaterialfv(face, parameterName, floatBuffer));
		for (int i = 0; i < parameterCount; ++i) {
			parameters[offset + i] = (int) (floatBuffer.get(i) * 65536.0f);
		}
	}

	public final synchronized void glGetMaterialxv(final int face, final int parameterName, final IntBuffer intBuffer) {
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getStateParameterCount(parameterName));
		EGL10Impl.g3d.sync(() -> GL11.glGetMaterialfv(face, parameterName, floatBuffer));
		for (int i = 0; i < parameterCount; ++i) {
			intBuffer.put((int) (floatBuffer.get(i) * 65536.0f));
		}
	}

	public final synchronized void glGetPointerv(final int parameterName, final Buffer[] parameters) {
		if (parameters == null || parameters.length < 1) {
			throw new IllegalArgumentException();
		}
		// TODO
//		PointerBuffer pointerBuffer = BufferUtils.createPointerBuffer(1);
//		EGL10Impl.g3d.sync(() -> GL11.glGetPointerv(n, pointerBuffer));
//		array[0] = pointerBuffer.get();
	}

	public final synchronized void glGetTexEnvfv(final int target, final int parameterName, final float[] parameters, final int offset) {
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getTexEnvParameterCount(parameterName));
		EGL10Impl.g3d.sync(() -> GL11.glGetTexEnvfv(target, parameterName, floatBuffer));
		floatBuffer.get(parameters, offset, parameterCount);
	}

	public final synchronized void glGetTexEnvfv(final int target, final int parameterName, final FloatBuffer floatBuffer) {
		EGL10Impl.g3d.sync(() -> GL11.glGetTexEnvfv(target, parameterName, floatBuffer));
	}

	public final synchronized void glGetTexEnviv(final int target, final int parameterName, final int[] parameters, final int offset) {
		final int parameterCount;
		final IntBuffer intBuffer = BufferUtils.createIntBuffer(parameterCount = GLConfiguration.getTexEnvParameterCount(parameterName));
		EGL10Impl.g3d.sync(() -> GL11.glGetTexEnviv(target, parameterName, intBuffer));
		intBuffer.get(parameters, offset, parameterCount);
	}

	public final synchronized void glGetTexEnviv(final int target, final int parameterName, final IntBuffer intBuffer) {
		EGL10Impl.g3d.sync(() -> GL11.glGetTexEnviv(target, parameterName, intBuffer));
	}

	public final synchronized void glGetTexEnvxv(final int target, final int parameterName, final int[] parameters, final int offset) {
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getTexEnvParameterCount(parameterName));
		EGL10Impl.g3d.sync(() -> GL11.glGetTexEnvfv(target, parameterName, floatBuffer));
		for (int i = 0; i < parameterCount; ++i) {
			parameters[offset + i] = (int) (floatBuffer.get(i) * 65536.0f);
		}
	}

	public final synchronized void glGetTexEnvxv(final int target, final int parameterName, final IntBuffer intBuffer) {
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getTexEnvParameterCount(parameterName));
		EGL10Impl.g3d.sync(() -> GL11.glGetTexEnvfv(target, parameterName, floatBuffer));
		for (int i = 0; i < parameterCount; ++i) {
			intBuffer.put((int) (floatBuffer.get(i) * 65536.0f));
		}
	}

	public final synchronized void glGetTexParameterfv(final int target, final int parameterName, final float[] parameters, final int offset) {
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getTexEnvParameterCount(parameterName));
		EGL10Impl.g3d.sync(() -> GL11.glGetTexParameterfv(target, parameterName, floatBuffer));
		floatBuffer.get(parameters, offset, parameterCount);
	}

	public final synchronized void glGetTexParameterfv(final int target, final int parameterName, final FloatBuffer floatBuffer) {
		EGL10Impl.g3d.sync(() -> GL11.glGetTexParameterfv(target, parameterName, floatBuffer));
	}

	public final synchronized void glGetTexParameteriv(final int target, final int parameterName, final int[] parameters, final int offset) {
		final int parameterCount;
		final IntBuffer intBuffer = BufferUtils.createIntBuffer(parameterCount = GLConfiguration.getTexEnvParameterCount(parameterName));
		EGL10Impl.g3d.sync(() -> GL11.glGetTexParameteriv(target, parameterName, intBuffer));
		intBuffer.get(parameters, offset, parameterCount);
	}

	public final synchronized void glGetTexParameteriv(final int target, final int parameterName, final IntBuffer intBuffer) {
		EGL10Impl.g3d.sync(() -> GL11.glGetTexParameteriv(target, parameterName, intBuffer));
	}

	public final synchronized void glGetTexParameterxv(final int target, final int parameterName, final int[] parameters, final int offset) {
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getTexEnvParameterCount(parameterName));
		EGL10Impl.g3d.sync(() -> GL11.glGetTexParameterfv(target, parameterName, floatBuffer));
		for (int i = 0; i < parameterCount; ++i) {
			parameters[offset + i] = (int) (floatBuffer.get(i) * 65536.0f);
		}
	}

	public final synchronized void glGetTexParameterxv(final int target, final int parameterName, final IntBuffer intBuffer) {
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getTexEnvParameterCount(parameterName));
		EGL10Impl.g3d.sync(() -> GL11.glGetTexParameterfv(target, parameterName, floatBuffer));
		for (int i = 0; i < parameterCount; ++i) {
			intBuffer.put((int) (floatBuffer.get(i) * 65536.0f));
		}
	}

	public final synchronized void glDrawTexsOES(final short x, final short y, final short z, final short width, final short height) {
		this.glDrawTexfOES(x, y, z, width, height);
	}

	public final synchronized void glDrawTexiOES(final int x, final int y, final int z, final int width, final int height) {
		this.glDrawTexfOES(x, y, z, width, height);
	}

	public final synchronized void glDrawTexfOES(final float x, final float y, final float z, final float width, final float height) {
		if (!GLConfiguration.OES_draw_texture) {
			throw new UnsupportedOperationException("OES_draw_texture extension not available");
		}
	}

	public final synchronized void glDrawTexxOES(final int x, final int y, final int z, final int width, final int height) {
		this.glDrawTexfOES(x / 65536.0f, y / 65536.0f, z / 65536.0f, width / 65536.0f, height / 65536.0f);
	}

	public final synchronized void glDrawTexsvOES(final short[] coords, final int offset) {
		this.glDrawTexfOES(coords[offset], coords[offset + 1], coords[offset + 2], coords[offset + 3], coords[offset + 4]);
	}

	public final synchronized void glDrawTexsvOES(final ShortBuffer shortBuffer) {
		short[] a = new short[5];
		shortBuffer.get(a);
		this.glDrawTexsvOES(a, 0);
	}

	public final synchronized void glDrawTexivOES(final int[] coords, final int offset) {
		this.glDrawTexfOES(coords[offset], coords[offset + 1], coords[offset + 2], coords[offset + 3], coords[offset + 4]);
	}

	public final synchronized void glDrawTexivOES(final IntBuffer intBuffer) {
		int[] a = new int[5];
		intBuffer.get(a);
		this.glDrawTexivOES(a, 0);
	}

	public final synchronized void glDrawTexxvOES(final int[] coords, final int offset) {
		this.glDrawTexfOES(coords[offset] / 65536.0f, coords[offset + 1] / 65536.0f, coords[offset + 2] / 65536.0f, coords[offset + 3] / 65536.0f, coords[offset + 4] / 65536.0f);
	}

	public final synchronized void glDrawTexxvOES(final IntBuffer intBuffer) {
		int[] a = new int[5];
		intBuffer.get(a);
		this.glDrawTexxvOES(a, 0);
	}

	public final synchronized void glDrawTexfvOES(final float[] coords, final int offset) {
		this.glDrawTexfOES(coords[offset], coords[offset + 1], coords[offset + 2], coords[offset + 3], coords[offset + 4]);
	}

	public final synchronized void glDrawTexfvOES(final FloatBuffer floatBuffer) {
		float[] a = new float[5];
		floatBuffer.get(a);
		this.glDrawTexfvOES(a, 0);
	}

	public final synchronized void glCurrentPaletteMatrixOES(final int matrixPaletteIndex) {
		if (!GLConfiguration.OES_matrix_pallete) {
			throw new UnsupportedOperationException("OES_matrix_palette extension not available");
		}
		if (matrixPaletteIndex >= 0 && matrixPaletteIndex < paletteMatrices.length) {
			this.currentPaletteMatrix = matrixPaletteIndex;
		}
	}

	public final synchronized void glLoadPaletteFromModelViewMatrixOES() {
		if (!GLConfiguration.OES_matrix_pallete) {
			throw new UnsupportedOperationException("OES_matrix_palette extension not available");
		}
		final FloatBuffer fb = BufferUtils.createFloatBuffer(16);
		EGL10Impl.g3d.sync(() -> GL11.glGetFloatv(GL11.GL_MODELVIEW_MATRIX, fb));

		fb.position(0);
		fb.get(paletteMatrices[currentPaletteMatrix]);
	}

	public final synchronized void glMatrixIndexPointerOES(final int size, final int type, final int stride, final Buffer buffer) {
		if (!GLConfiguration.OES_matrix_pallete) {
			throw new UnsupportedOperationException("OES_matrix_palette extension not available");
		}
		this.oesMatrixIndexBuffer = buffer;
		this.oesMatrixIndexSize = size;
		this.oesMatrixIndexType = type;
		this.oesMatrixIndexStride = stride;
		this.oesMatrixIndexIsOffset = false;
	}

	public final synchronized void glMatrixIndexPointerOES(final int size, final int type, final int stride, final int offset) {
		if (!GLConfiguration.OES_matrix_pallete) {
			throw new UnsupportedOperationException("OES_matrix_palette extension not available");
		}
		this.oesMatrixIndexBuffer = null;
		this.oesMatrixIndexSize = size;
		this.oesMatrixIndexType = type;
		this.oesMatrixIndexStride = stride;
		this.oesMatrixIndexOffset = offset;
		this.oesMatrixIndexIsOffset = true;
	}

	public final synchronized void glWeightPointerOES(final int size, final int type, final int stride, final Buffer buffer) {
		if (!GLConfiguration.OES_matrix_pallete) {
			throw new UnsupportedOperationException("OES_matrix_palette extension not available");
		}
		this.oesWeightBuffer = buffer;
		this.oesWeightSize = size;
		this.oesWeightType = type;
		this.oesWeightStride = stride;
		this.oesWeightIsOffset = false;
	}

	public final synchronized void glWeightPointerOES(final int size, final int type, final int stride, final int offset) {
		if (!GLConfiguration.OES_matrix_pallete) {
			throw new UnsupportedOperationException("OES_matrix_palette extension not available");
		}
		this.oesWeightBuffer = null;
		this.oesWeightSize = size;
		this.oesWeightType = type;
		this.oesWeightStride = stride;
		this.oesWeightOffset = offset;
		this.oesWeightIsOffset = true;
	}


	private static void checkTextureCubeMapExt() {
		if (!GLConfiguration.OES_texture_cube_map) {
			throw new UnsupportedOperationException("OES_texture_cube_map extension not available");
		}
	}

	public final synchronized void glTexGenf(final int coord, final int parameterName, final float parameter) {
		checkTextureCubeMapExt();
		EGL10Impl.g3d.sync(() -> GL11.glTexGenf(coord, parameterName, parameter));
	}

	public final synchronized void glTexGeni(final int coord, final int parameterName, final int parameter) {
		checkTextureCubeMapExt();
		EGL10Impl.g3d.sync(() -> GL11.glTexGeni(coord, parameterName, parameter));
	}

	public final synchronized void glTexGenx(final int coord, final int parameterName, final int parameter) {
		checkTextureCubeMapExt();
		EGL10Impl.g3d.sync(() -> GL11.glTexGenf(coord, parameterName, parameter / 65536.0f));
	}

	public final synchronized void glTexGenfv(final int coord, final int parameterName, final float[] parameters, final int offset) {
		checkTextureCubeMapExt();
		final int parameterCount;
		final FloatBuffer floatBuffer;
		(floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getTexGenParameterCount())).put(parameters, offset, parameterCount);
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glTexGenfv(coord, parameterName, floatBuffer));
	}

	public final synchronized void glTexGenfv(final int coord, final int parameterName, final FloatBuffer floatBuffer) {
		checkTextureCubeMapExt();
		EGL10Impl.g3d.sync(() -> GL11.glTexGenfv(coord, parameterName, floatBuffer));
	}

	public final synchronized void glTexGeniv(final int coord, final int parameterName, final int[] parameters, final int offset) {
		checkTextureCubeMapExt();
		final int parameterCount;
		final IntBuffer intBuffer;
		(intBuffer = BufferUtils.createIntBuffer(parameterCount = GLConfiguration.getTexGenParameterCount())).put(parameters, offset, parameterCount);
		intBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glTexGeniv(coord, parameterName, intBuffer));
	}

	public final synchronized void glTexGeniv(final int coord, final int parameterName, final IntBuffer intBuffer) {
		checkTextureCubeMapExt();
		EGL10Impl.g3d.sync(() -> GL11.glTexGeniv(coord, parameterName, intBuffer));
	}

	public final synchronized void glTexGenxv(final int coord, final int parameterName, final int[] parameters, final int offset) {
		checkTextureCubeMapExt();
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getTexGenParameterCount());
		for (int i = 0; i < parameterCount; ++i) {
			floatBuffer.put(parameters[i] / 65536.0f);
		}
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glTexGenfv(coord, parameterName, floatBuffer));
	}

	public final synchronized void glTexGenxv(final int coord, final int parameterName, final IntBuffer intBuffer) {
		checkTextureCubeMapExt();
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getTexGenParameterCount());
		for (int i = 0; i < parameterCount; ++i) {
			floatBuffer.put(intBuffer.get() / 65536.0f);
		}
		floatBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL11.glTexGenfv(coord, parameterName, floatBuffer));
	}

	public final synchronized void glGetTexGenfv(final int coord, final int parameterName, final float[] parameters, final int offset) {
		checkTextureCubeMapExt();
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getTexGenParameterCount());
		EGL10Impl.g3d.sync(() -> GL11.glGetTexGenfv(coord, parameterName, floatBuffer));
		floatBuffer.get(parameters, offset, parameterCount);
	}

	public final synchronized void glGetTexGenfv(final int coord, final int parameterName, final FloatBuffer floatBuffer) {
		checkTextureCubeMapExt();
		EGL10Impl.g3d.sync(() -> GL11.glGetTexGenfv(coord, parameterName, floatBuffer));
	}

	public final synchronized void glGetTexGeniv(final int coord, final int parameterName, final int[] parameters, final int offset) {
		checkTextureCubeMapExt();
		final int parameterCount;
		final IntBuffer intBuffer = BufferUtils.createIntBuffer(parameterCount = GLConfiguration.getTexGenParameterCount());
		EGL10Impl.g3d.sync(() -> GL11.glGetTexGeniv(coord, parameterName, intBuffer));
		intBuffer.get(parameters, offset, parameterCount);
	}

	public final synchronized void glGetTexGeniv(final int coord, final int parameterName, final IntBuffer intBuffer) {
		checkTextureCubeMapExt();
		EGL10Impl.g3d.sync(() -> GL11.glGetTexGeniv(coord, parameterName, intBuffer));
	}

	public final synchronized void glGetTexGenxv(final int coord, final int parameterName, final int[] parameters, final int offset) {
		checkTextureCubeMapExt();
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getTexGenParameterCount());
		EGL10Impl.g3d.sync(() ->GL11.glGetTexGenfv(coord, parameterName, floatBuffer));
		for (int i = 0; i < parameterCount; ++i) {
			parameters[i + offset] = (int) (floatBuffer.get(i) * 65536.0f);
		}
	}

	public final synchronized void glGetTexGenxv(final int coord, final int parameterName, final IntBuffer intBuffer) {
		checkTextureCubeMapExt();
		final int parameterCount;
		final FloatBuffer floatBuffer = BufferUtils.createFloatBuffer(parameterCount = GLConfiguration.getTexGenParameterCount());
		EGL10Impl.g3d.sync(() ->GL11.glGetTexGenfv(coord, parameterName, floatBuffer));
		for (int i = 0; i < parameterCount; ++i) {
			intBuffer.put((int) (floatBuffer.get(i) * 65536.0f));
		}
	}

	public final synchronized void glBlendEquation(final int mode) {
		if (!GLConfiguration.OES_blend_subtract) {
			throw new UnsupportedOperationException("OES_blend_subtract extension not available");
		}
		EGL10Impl.g3d.sync(() -> GL14.glBlendEquation(mode));
	}

	public final synchronized void glBlendFuncSeparate(final int sourceFactorRGB, final int destinationFactorRGB, final int sourceFactorAlpha, final int destinationFactorAlpha) {
		if (!GLConfiguration.OES_blend_func_separate) {
			throw new UnsupportedOperationException("OES_blend_func_separate extension not available");
		}
		EGL10Impl.g3d.sync(() -> GL14.glBlendFuncSeparate(sourceFactorRGB, destinationFactorRGB, sourceFactorAlpha, destinationFactorAlpha));
	}

	public final synchronized void glBlendEquationSeparate(final int modeRGB, final int modeAlpha) {
		if (!GLConfiguration.OES_blend_equations_separate) {
			throw new UnsupportedOperationException("OES_blend_equations_separate extension not available");
		}
		EGL10Impl.g3d.sync(() -> GL20.glBlendEquationSeparate(modeRGB, modeAlpha));
	}

	private void checkFramebufferExt() {
		if (!GLConfiguration.OES_framebuffer_object) {
			throw new UnsupportedOperationException("OES_framebuffer_object extension not available");
		}
	}

	public final synchronized boolean glIsRenderbufferOES(final int renderbuffer) {
		checkFramebufferExt();
		EGL10Impl.g3d.sync(() -> temp = GL30.glIsRenderbuffer(renderbuffer));
		return (boolean) temp;
	}

	public final synchronized void glBindRenderbufferOES(final int target, final int renderbuffer) {
		checkFramebufferExt();
		EGL10Impl.g3d.sync(() -> GL30.glBindRenderbuffer(target, renderbuffer));
	}

	public final synchronized void glDeleteRenderbuffersOES(final int count, final int[] renderbuffers, final int offset) {
		checkFramebufferExt();
		IntBuffer intBuffer = BufferUtils.createIntBuffer(count);
		intBuffer.put(renderbuffers, offset, count);
		intBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL30.glDeleteRenderbuffers(intBuffer));
	}

	public final synchronized void glDeleteRenderbuffersOES(final int count, final IntBuffer intBuffer) {
		checkFramebufferExt();
		int l = intBuffer.limit();
		intBuffer.limit(count + intBuffer.position());
		EGL10Impl.g3d.sync(() -> GL30.glDeleteRenderbuffers(intBuffer));
		intBuffer.limit(l);
	}

	public final synchronized void glGenRenderbuffersOES(final int count, final int[] renderbuffers, final int offset) {
		checkFramebufferExt();
		IntBuffer intBuffer = BufferUtils.createIntBuffer(count);
		EGL10Impl.g3d.sync(() -> GL30.glGenRenderbuffers(intBuffer));
		intBuffer.get(renderbuffers, offset, count);
	}

	public final synchronized void glGenRenderbuffersOES(final int count, final IntBuffer intBuffer) {
		checkFramebufferExt();
		int l = intBuffer.limit();
		intBuffer.limit(count + intBuffer.position());
		EGL10Impl.g3d.sync(() -> GL30.glGenRenderbuffers(intBuffer));
		intBuffer.limit(l);
	}

	public final synchronized void glRenderbufferStorageOES(final int target, final int internalFormat, final int width, final int height) {
		checkFramebufferExt();
		EGL10Impl.g3d.sync(() -> GL30.glRenderbufferStorage(target, internalFormat, width, height));
	}

	public final synchronized void glGetRenderbufferParameterivOES(final int target, final int parameterName, final int[] parameters, final int offset) {
		checkFramebufferExt();
		int length = 1; // TODO ?
		IntBuffer intBuffer = BufferUtils.createIntBuffer(length);
		EGL10Impl.g3d.sync(() -> GL30.glGetRenderbufferParameteriv(target, parameterName, intBuffer));
		intBuffer.get(parameters, target, length);
	}

	public final synchronized void glGetRenderbufferParameterivOES(final int target, final int parameterName, final IntBuffer intBuffer) {
		checkFramebufferExt();
		EGL10Impl.g3d.sync(() -> GL30.glGetRenderbufferParameteriv(target, parameterName, intBuffer));
	}

	public final synchronized boolean glIsFramebufferOES(final int framebuffer) {
		checkFramebufferExt();
		EGL10Impl.g3d.sync(() -> temp = GL30.glIsFramebuffer(framebuffer));
		return (boolean) temp;
	}

	public final synchronized void glBindFramebufferOES(final int target, final int framebuffer) {
		checkFramebufferExt();
		EGL10Impl.g3d.sync(() -> GL30.glBindFramebuffer(target, framebuffer));
	}

	public final synchronized void glDeleteFramebuffersOES(final int count, final int[] framebuffers, final int offset) {
		checkFramebufferExt();
		IntBuffer intBuffer = BufferUtils.createIntBuffer(count);
		intBuffer.put(framebuffers, offset, count);
		intBuffer.position(0);
		EGL10Impl.g3d.sync(() -> GL30.glDeleteFramebuffers(intBuffer));
	}

	public final synchronized void glDeleteFramebuffersOES(final int count, final IntBuffer intBuffer) {
		checkFramebufferExt();
		int l = intBuffer.limit();
		intBuffer.limit(count + intBuffer.position());
		EGL10Impl.g3d.sync(() -> GL30.glDeleteFramebuffers(intBuffer));
		intBuffer.limit(l);
	}

	public final synchronized void glGenFramebuffersOES(final int count, final int[] framebuffers, final int offset) {
		checkFramebufferExt();
		IntBuffer intBuffer = BufferUtils.createIntBuffer(count);
		EGL10Impl.g3d.sync(() -> GL30.glGenFramebuffers(intBuffer));
		intBuffer.get(framebuffers, offset, count);
	}

	public final synchronized void glGenFramebuffersOES(final int count, final IntBuffer intBuffer) {
		checkFramebufferExt();
		int l = intBuffer.limit();
		intBuffer.limit(count + intBuffer.position());
		EGL10Impl.g3d.sync(() -> GL30.glGenFramebuffers(intBuffer));
		intBuffer.limit(l);
	}

	public final synchronized int glCheckFramebufferStatusOES(final int target) {
		checkFramebufferExt();
		EGL10Impl.g3d.sync(() -> temp = GL30.glCheckFramebufferStatus(target));
		return (int) temp;
	}

	public final synchronized void glFramebufferTexture2DOES(final int target, final int attachment, final int textureTarget, final int texture, final int level) {
		checkFramebufferExt();
		EGL10Impl.g3d.sync(() -> GL30.glFramebufferTexture2D(target, attachment, textureTarget, texture, level));
	}

	public final synchronized void glFramebufferRenderbufferOES(final int target, final int attachment, final int renderbufferTarget, final int renderbuffer) {
		checkFramebufferExt();
		EGL10Impl.g3d.sync(() -> GL30.glFramebufferRenderbuffer(target, attachment, renderbufferTarget, renderbuffer));
	}

	public final synchronized void glGetFramebufferAttachmentParameterivOES(final int target, final int attachment, final int parameterName, final int[] parameters, final int offset) {
		checkFramebufferExt();
		int length = 1; // TODO ?
		IntBuffer intBuffer = BufferUtils.createIntBuffer(length);
		EGL10Impl.g3d.sync(() -> GL30.glGetFramebufferAttachmentParameteriv(target, attachment, parameterName, intBuffer));
		intBuffer.get(parameters, target, length);
	}

	public final synchronized void glGetFramebufferAttachmentParameterivOES(final int target, final int attachment, final int parameterName, final IntBuffer intBuffer) {
		checkFramebufferExt();
		EGL10Impl.g3d.sync(() -> GL30.glGetFramebufferAttachmentParameteriv(target, attachment, parameterName, intBuffer));
	}

	public final synchronized void glGenerateMipmapOES(final int target) {
		checkFramebufferExt();
		EGL10Impl.g3d.sync(() -> GL30.glGenerateMipmap(target));
	}

	public final synchronized void glPointSizePointerOES(final int type, final int stride, final Buffer buffer) {
		System.out.println("OES is not implemented.");
	}

	public final synchronized void glPointSizePointerOES(final int type, final int stride, final int offset) {
		System.out.println("OES is not implemented.");
	}

	private static void readIndices(final Buffer buf, final int vertexIndex, final int indexSize, final int strideBytes, final int type, final int[] out) {
		if (buf == null) return;

		if (type == GL11.GL_UNSIGNED_BYTE) {
			ByteBuffer bb = (ByteBuffer) buf;
			final int stride = (strideBytes == 0) ? indexSize : strideBytes;
			final int pos = vertexIndex * stride;
			for (int i = 0; i < indexSize; i++) {
				out[i] = bb.get(pos + i) & 0xFF;
			}
		} else if (type == GL11.GL_UNSIGNED_SHORT) {
			ShortBuffer sb = (ShortBuffer) buf;
			final int strideElems = (strideBytes == 0) ? indexSize : (strideBytes / 2);
			final int pos = vertexIndex * strideElems;
			for (int i = 0; i < indexSize; i++) {
				out[i] = sb.get(pos + i) & 0xFFFF;
			}
		}
	}

	private static void readWeights(final Buffer buf, final int vertexIndex, final int weightSize, final int strideBytes, final int type, final float[] out) {
		if (buf == null) return;

		if (type == GL11.GL_FLOAT) {
			FloatBuffer fb = (FloatBuffer) buf;
			final int strideElems = (strideBytes == 0) ? weightSize : (strideBytes / 4);
			final int pos = vertexIndex * strideElems;
			for (int i = 0; i < weightSize; i++) {
				out[i] = fb.get(pos + i);
			}
		}
	}

	private static void mulMat4Vec4(final float[] m, final float[] v, final float[] out) {
		for (int row = 0; row < 4; row++) {
			out[row] = m[row] * v[0] + m[4 + row] * v[1] + m[8 + row] * v[2] + m[12 + row] * v[3];
		}
	}

	private static void mulMat3Vec3(final float[] m, final float[] v, final float[] out) {
		out[0] = m[0] * v[0] + m[4] * v[1] + m[8] * v[2];
		out[1] = m[1] * v[0] + m[5] * v[1] + m[9] * v[2];
		out[2] = m[2] * v[0] + m[6] * v[1] + m[10] * v[2];
	}

	private static void normalizeVec3(final float[] v) {
		float len = (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
		if (len != 0.0f) {
			v[0] /= len;
			v[1] /= len;
			v[2] /= len;
		}
	}

	private boolean trySoftwareSkinAndDrawArrays(final int mode, final int first, final int count) {
		if (!this.oesMatrixPaletteEnabled || !this.oesMatrixIndexArrayEnabled || !this.oesWeightArrayEnabled) return false;
		if (this.vertexBuffer == null) return false;
		if (this.oesMatrixIndexIsOffset || this.oesWeightIsOffset || this.vertexIsOffset || (normalArrayEnabled && normalIsOffset)) {
			return false;
		}

		if (this.vertexType != GL11.GL_FLOAT || this.oesWeightType != GL11.GL_FLOAT || (normalArrayEnabled && this.normalType != GL11.GL_FLOAT)) return false;
		if (this.oesMatrixIndexType != GL11.GL_UNSIGNED_BYTE && this.oesMatrixIndexType != GL11.GL_UNSIGNED_SHORT) return false;

		final int vSize = this.vertexSize;
		final FloatBuffer srcV = this.vertexBuffer;
		final FloatBuffer skinnedVerts = BufferUtils.createFloatBuffer(count * vSize);

		// Handle normals
		final FloatBuffer srcN = normalArrayEnabled ? (FloatBuffer) this.normalBuffer : null;
		final FloatBuffer skinnedNormals = normalArrayEnabled ? BufferUtils.createFloatBuffer(count * 3) : null;
		final float[] origN = normalArrayEnabled ? new float[3] : null;
		final float[] tmpN = normalArrayEnabled ? new float[3] : null;
		final float[] accumN = normalArrayEnabled ? new float[3] : null;


		final int[] indices = new int[this.oesMatrixIndexSize];
		final float[] weights = new float[this.oesWeightSize];
		final float[] origV = new float[4];
		final float[] tmpV = new float[4];
		final float[] accumV = new float[4];

		for (int vi = 0; vi < count; vi++) {
			final int vertIndex = first + vi;

			accumV[0] = 0f; accumV[1] = 0f; accumV[2] = 0f; accumV[3] = 0f;
			origV[0] = 0f; origV[1] = 0f; origV[2] = 0f; origV[3] = 1f;

			// Read original vertex position
			final int floatsPerVertex = (this.vertexStride == 0) ? vSize : (this.vertexStride / 4);
			final int vPos = vertIndex * floatsPerVertex;
			for (int a = 0; a < vSize; a++) origV[a] = srcV.get(vPos + a);

			// Read original normal if enabled
			if (normalArrayEnabled) {
				accumN[0] = 0f; accumN[1] = 0f; accumN[2] = 0f;
				final int floatsPerNormal = (this.normalStride == 0) ? 3 : (this.normalStride / 4);
				final int nPos = vertIndex * floatsPerNormal;
				for (int a = 0; a < 3; a++) origN[a] = srcN.get(nPos + a);
			}

			readIndices(this.oesMatrixIndexBuffer, vertIndex, this.oesMatrixIndexSize, this.oesMatrixIndexStride, this.oesMatrixIndexType, indices);
			readWeights(this.oesWeightBuffer, vertIndex, this.oesWeightSize, this.oesWeightStride, this.oesWeightType, weights);

			for (int k = 0; k < this.oesWeightSize; k++) {
				final int mi = indices[k];
				if (mi < 0 || mi >= paletteMatrices.length) continue;
				final float[] matrix = paletteMatrices[mi];
				final float w = weights[k];

				// Accumulate vertex position
				mulMat4Vec4(matrix, origV, tmpV);
				accumV[0] += tmpV[0] * w;
				accumV[1] += tmpV[1] * w;
				accumV[2] += tmpV[2] * w;
				accumV[3] += tmpV[3] * w;

				// Accumulate normal
				if (normalArrayEnabled) {
					mulMat3Vec3(matrix, origN, tmpN);
					accumN[0] += tmpN[0] * w;
					accumN[1] += tmpN[1] * w;
					accumN[2] += tmpN[2] * w;
				}
			}

			// Write skinned vertex
			for (int a = 0; a < vSize; a++) skinnedVerts.put(accumV[a]);

			// Write skinned normal
			if (normalArrayEnabled) {
				normalizeVec3(accumN);
				skinnedNormals.put(accumN);
			}
		}
		skinnedVerts.position(0);
		if (skinnedNormals != null) skinnedNormals.position(0);

		EGL10Impl.g3d.sync(() -> {
			GL11.glMatrixMode(GL11.GL_MODELVIEW);
			GL11.glPushMatrix();
			GL11.glLoadIdentity();

			GL11.glVertexPointer(this.vertexSize, GL11.GL_FLOAT, 0, skinnedVerts);
			if (normalArrayEnabled) {
				GL11.glNormalPointer(GL11.GL_FLOAT, 0, skinnedNormals);
			}

			GL11.glDrawArrays(mode, 0, count);

			GL11.glMatrixMode(GL11.GL_MODELVIEW);
			GL11.glPopMatrix();

			// Restore original pointers
			if (this.vertexIsOffset) {
				GL11.glVertexPointer(this.vertexSize, this.vertexType, this.vertexStride, this.vertexOffset);
			} else if (this.vertexBuffer != null) {
				GL11.glVertexPointer(this.vertexSize, this.vertexType, this.vertexStride, this.vertexBuffer);
			}
			if (normalArrayEnabled) {
				GL11.glNormalPointer(this.normalType, this.normalStride, MemoryUtil.memAddress(this.normalBuffer));
			}
		});

		return true;
	}

	private boolean trySoftwareSkinAndDrawElements(final int mode, final int count, final int type, final Buffer indicesBuffer) {
		if (!this.oesMatrixPaletteEnabled || !this.oesMatrixIndexArrayEnabled || !this.oesWeightArrayEnabled) return false;
		if (this.vertexBuffer == null) return false;
		if (this.oesMatrixIndexIsOffset || this.oesWeightIsOffset || this.vertexIsOffset || (normalArrayEnabled && normalIsOffset)) {
			return false;
		}

		if (this.vertexType != GL11.GL_FLOAT || this.oesWeightType != GL11.GL_FLOAT || (normalArrayEnabled && this.normalType != GL11.GL_FLOAT)) return false;
		if (this.oesMatrixIndexType != GL11.GL_UNSIGNED_BYTE && this.oesMatrixIndexType != GL11.GL_UNSIGNED_SHORT) return false;
		if (type != GL11.GL_UNSIGNED_BYTE && type != GL11.GL_UNSIGNED_SHORT) return false;

		final int vSize = this.vertexSize;
		final FloatBuffer srcV = (FloatBuffer) this.vertexBuffer;
		final FloatBuffer skinnedVerts = BufferUtils.createFloatBuffer(count * vSize);

		final FloatBuffer srcN = normalArrayEnabled ? (FloatBuffer) this.normalBuffer : null;
		final FloatBuffer skinnedNormals = normalArrayEnabled ? BufferUtils.createFloatBuffer(count * 3) : null;
		final float[] origN = normalArrayEnabled ? new float[3] : null;
		final float[] tmpN = normalArrayEnabled ? new float[3] : null;
		final float[] accumN = normalArrayEnabled ? new float[3] : null;

		final int[] indices = new int[this.oesMatrixIndexSize];
		final float[] weights = new float[this.oesWeightSize];
		final float[] origV = new float[4];
		final float[] tmpV = new float[4];
		final float[] accumV = new float[4];

		indicesBuffer.position(0);

		for (int ei = 0; ei < count; ei++) {
			int vertexIndex;
			if (type == GL11.GL_UNSIGNED_SHORT) {
				vertexIndex = ((ShortBuffer)indicesBuffer).get(ei) & 0xFFFF;
			} else { // GL_UNSIGNED_BYTE
				vertexIndex = ((ByteBuffer)indicesBuffer).get(ei) & 0xFF;
			}

			accumV[0] = 0f; accumV[1] = 0f; accumV[2] = 0f; accumV[3] = 0f;
			origV[0] = 0f; origV[1] = 0f; origV[2] = 0f; origV[3] = 1f;

			final int floatsPerVertex = (this.vertexStride == 0) ? vSize : (this.vertexStride / 4);
			final int vPos = vertexIndex * floatsPerVertex;
			for (int a = 0; a < vSize; a++) origV[a] = srcV.get(vPos + a);

			if (normalArrayEnabled) {
				accumN[0] = 0f; accumN[1] = 0f; accumN[2] = 0f;
				final int floatsPerNormal = (this.normalStride == 0) ? 3 : (this.normalStride / 4);
				final int nPos = vertexIndex * floatsPerNormal;
				for (int a = 0; a < 3; a++) origN[a] = srcN.get(nPos + a);
			}

			readIndices(this.oesMatrixIndexBuffer, vertexIndex, this.oesMatrixIndexSize, this.oesMatrixIndexStride, this.oesMatrixIndexType, indices);
			readWeights(this.oesWeightBuffer, vertexIndex, this.oesWeightSize, this.oesWeightStride, this.oesWeightType, weights);

			for (int k = 0; k < this.oesWeightSize; k++) {
				final int mi = indices[k];
				if (mi < 0 || mi >= paletteMatrices.length) continue;
				final float[] matrix = paletteMatrices[mi];
				final float w = weights[k];

				// Accumulate vertex position
				mulMat4Vec4(matrix, origV, tmpV);
				accumV[0] += tmpV[0] * w;
				accumV[1] += tmpV[1] * w;
				accumV[2] += tmpV[2] * w;
				accumV[3] += tmpV[3] * w;

				// Accumulate normal (transformed by 3x3 rotation part of matrix)
				if (normalArrayEnabled) {
					mulMat3Vec3(matrix, origN, tmpN);
					accumN[0] += tmpN[0] * w;
					accumN[1] += tmpN[1] * w;
					accumN[2] += tmpN[2] * w;
				}
			}

			for (int a = 0; a < vSize; a++) skinnedVerts.put(accumV[a]);

			if (normalArrayEnabled) {
				normalizeVec3(accumN);
				skinnedNormals.put(accumN);
			}
		}

		skinnedVerts.position(0);
		if (skinnedNormals != null) skinnedNormals.position(0);

		EGL10Impl.g3d.sync(() -> {
			GL11.glMatrixMode(GL11.GL_MODELVIEW);
			GL11.glPushMatrix();

			GL11.glLoadIdentity();

			GL11.glVertexPointer(this.vertexSize, GL11.GL_FLOAT, 0, skinnedVerts);
			if (normalArrayEnabled) {
				GL11.glNormalPointer(GL11.GL_FLOAT, 0, skinnedNormals);
			}

			GL11.glDrawArrays(mode, 0, count);

			GL11.glMatrixMode(GL11.GL_MODELVIEW);
			GL11.glPopMatrix();

			if (this.vertexIsOffset) {
				GL11.glVertexPointer(this.vertexSize, this.vertexType, this.vertexStride, this.vertexOffset);
			} else if (this.vertexBuffer != null) {
				GL11.glVertexPointer(this.vertexSize, this.vertexType, this.vertexStride, this.vertexBuffer);
			}
			if (normalArrayEnabled) {
				GL11.glNormalPointer(this.normalType, this.normalStride, MemoryUtil.memAddress(this.normalBuffer));
			}
		});

		return true;
	}

	public synchronized void glDrawArrays(final int mode, final int first, final int count) {
		if (!trySoftwareSkinAndDrawArrays(mode, first, count)) {
			EGL10Impl.g3d.sync(() -> GL11.glDrawArrays(mode, first, count));
		}
	}

	public synchronized void glDrawElements(final int mode, final int count, final int type, final Buffer indices) {
		if (!trySoftwareSkinAndDrawElements(mode, count, type, indices)) {
			EGL10Impl.g3d.sync(() -> GL11.glDrawElements(mode, count, type, MemoryUtil.memAddress(indices)));
		}
	}

	public synchronized void glDrawElements(final int mode, final int count, final int type, final int indicesOffset) {
		EGL10Impl.g3d.async(() -> GL11.glDrawElements(mode, count, type, indicesOffset));
	}

	public synchronized void glDisable(final int capability) {
		if (capability == GL11Ext.GL_MATRIX_PALETTE_OES) {
			this.oesMatrixPaletteEnabled = false;
			return;
		}
		if (capability == GL11.GL_LIGHTING) {
			GL10Impl.lightingStateTouched = true;
		} else if (capability == GL11.GL_FOG) {
			GL10Impl.fogStateTouched = true;
		}
		EGL10Impl.g3d.async(() -> GL11.glDisable(capability));
	}

	public synchronized void glDisableClientState(final int array) {
		if (array == GL11Ext.GL_MATRIX_INDEX_ARRAY_OES) {
			this.oesMatrixIndexArrayEnabled = false;
			return;
		}
		if (array == GL11Ext.GL_WEIGHT_ARRAY_OES) {
			this.oesWeightArrayEnabled = false;
			return;
		}
		if (array == GL11.GL_NORMAL_ARRAY) {
			this.normalArrayEnabled = false;
		}
		EGL10Impl.g3d.async(() -> GL11.glDisableClientState(array));
	}

	public synchronized void glEnable(final int capability) {
		if (capability == GL11Ext.GL_MATRIX_PALETTE_OES) {
			this.oesMatrixPaletteEnabled = true;
			return;
		}
		if (capability == GL11.GL_LIGHTING) {
			GL10Impl.lightingStateTouched = true;
		} else if (capability == GL11.GL_FOG) {
			GL10Impl.fogStateTouched = true;
		}
		EGL10Impl.g3d.async(() -> GL11.glEnable(capability));
	}

	public synchronized void glEnableClientState(final int array) {
		if (array == GL11Ext.GL_MATRIX_INDEX_ARRAY_OES) {
			this.oesMatrixIndexArrayEnabled = true;
			return;
		}
		if (array == GL11Ext.GL_WEIGHT_ARRAY_OES) {
			this.oesWeightArrayEnabled = true;
			return;
		}
		if (array == GL11.GL_NORMAL_ARRAY) {
			this.normalArrayEnabled = true;
		}
		EGL10Impl.g3d.async(() -> GL11.glEnableClientState(array));
	}

	public GL11Impl(final EGLContext eglContext) {
		super(eglContext);
	}
}