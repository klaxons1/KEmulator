package emulator.graphics3D.m3g;

import emulator.graphics3D.Transform3D;
import javax.microedition.m3g.*;

public final class RenderObject {
	public Node node;
	public Transform trans;

	public int submeshIndex;
	public int sortKey;
	public float alphaFactor;
	public float depth;

	private float refX;
	private float refY;
	private float refZ;

	public RenderObject(Node node, Transform trans, int submeshIndex, RenderPipe renderPipe) {
		this.node = node;
		this.trans = new Transform(trans);
		this.submeshIndex = submeshIndex;

		if (node instanceof Mesh) {
			float[] scaleBias = new float[4];
			VertexBuffer vertexBuffer = ((Mesh) node).getVertexBuffer();
			if (vertexBuffer != null && vertexBuffer.getPositions(scaleBias) != null) {
				refX = scaleBias[1];
				refY = scaleBias[2];
				refZ = scaleBias[3];
			}
		}

		Appearance appearance;
		if (node instanceof Sprite3D) {
			sortKey = getSortKey(((Sprite3D) node).getAppearance());
		} else {
			sortKey = getSortKey(((Mesh) node).getAppearance(submeshIndex));
		}

		alphaFactor = renderPipe.getEffectiveAlphaFactor(node);
	}

	public void computeDepth(Transform inverseCamera) {
		Transform3D modelTransform = (Transform3D) trans.getImpl();
		float[] modelMatrix = modelTransform.m_matrix;
		float worldX = modelMatrix[0] * refX + modelMatrix[1] * refY + modelMatrix[2] * refZ + modelMatrix[3];
		float worldY = modelMatrix[4] * refX + modelMatrix[5] * refY + modelMatrix[6] * refZ + modelMatrix[7];
		float worldZ = modelMatrix[8] * refX + modelMatrix[9] * refY + modelMatrix[10] * refZ + modelMatrix[11];

		Transform3D cameraTransform = (Transform3D) inverseCamera.getImpl();
		float[] cameraMatrix = cameraTransform.m_matrix;
		// Eye-space Z is negative in front of the camera; negate so larger is farther.
		float cameraDepth = -(cameraMatrix[8] * worldX + cameraMatrix[9] * worldY + cameraMatrix[10] * worldZ + cameraMatrix[11]);
		depth = cameraDepth == 0.0F ? 0.0F : cameraDepth;
	}

	private int getSortKey(Appearance appearance) {
		int sortKey = appearance.getLayer() * 2;

		if (appearance.getCompositingMode() != null && appearance.getCompositingMode().getBlending() != CompositingMode.REPLACE) {
			sortKey++;
		}

		return sortKey;
	}
}
