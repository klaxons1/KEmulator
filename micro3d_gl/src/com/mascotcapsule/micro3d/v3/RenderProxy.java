/*
 *  Copyright 2022 Yury Kharchenko
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */

package com.mascotcapsule.micro3d.v3;

import ru.woesss.j2me.micro3d.Render;
import ru.woesss.j2me.micro3d.TextureImpl;

import static ru.woesss.j2me.micro3d.MathUtil.TO_FLOAT;

public class RenderProxy {

	static void getViewTrans(AffineTrans transform, float[] output, int matrixIndex) {
		int offset = matrixIndex * 12;
		output[offset++] = transform.m00 * TO_FLOAT;
		output[offset++] = transform.m10 * TO_FLOAT;
		output[offset++] = transform.m20 * TO_FLOAT;
		output[offset++] = transform.m01 * TO_FLOAT;
		output[offset++] = transform.m11 * TO_FLOAT;
		output[offset++] = transform.m21 * TO_FLOAT;
		output[offset++] = transform.m02 * TO_FLOAT;
		output[offset++] = transform.m12 * TO_FLOAT;
		output[offset++] = transform.m22 * TO_FLOAT;
		output[offset++] = transform.m03;
		output[offset++] = transform.m13;
		output[offset  ] = transform.m23;
	}

	static void setTextureArray(Render render, Texture[] textures) {
		if (textures != null) {
			int textureCount = textures.length;
			if (textureCount > 0) {
				if (textureCount > 16) {
					textureCount = 16;
				}
				TextureImpl[] textureImplementations = new TextureImpl[textureCount];
				for (int i = 0; i < textureCount; i++) {
					Texture texture = textures[i];
					if (texture == null) {
						throw new NullPointerException();
					}
					textureImplementations[i] = texture.impl;
				}
				render.setTextureArray(textureImplementations);
			}
		}
	}

	static void setEffects(Render render, Effect3D effect) {
		int attributes = render.getAttributes();
		Light light = effect.light;
		if (light != null) {
			int ambientIntensity = light.ambIntensity;
			int directionalIntensity = light.dirIntensity;
			Vector3D direction = light.direction;
			render.setLight(ambientIntensity, directionalIntensity, direction.x, direction.y, direction.z);
			attributes |= Graphics3D.ENV_ATTR_LIGHTING;
		} else {
			attributes &= ~Graphics3D.ENV_ATTR_LIGHTING;
		}

		int shading = effect.shading;
		if (shading == Effect3D.TOON_SHADING) {
			attributes |= Graphics3D.ENV_ATTR_TOON_SHADING;
			render.setToonParam(effect.toonThreshold, effect.toonHigh, effect.toonLow);
		} else {
			attributes &= ~Graphics3D.ENV_ATTR_TOON_SHADING;
		}


		boolean transparencyEnabled = effect.isTransparency;
		if (transparencyEnabled) {
			attributes |= Graphics3D.ENV_ATTR_SEMI_TRANSPARENT;
		} else {
			attributes &= ~Graphics3D.ENV_ATTR_SEMI_TRANSPARENT;
		}

		Texture specular = effect.texture;
		if (specular != null) {
			attributes |= Graphics3D.ENV_ATTR_SPHERE_MAP;
			render.setSphereTexture(specular.impl);
		} else {
			attributes &= ~Graphics3D.ENV_ATTR_SPHERE_MAP;
		}

		render.setAttribute(attributes);
	}

	static void setProjection(Render render, FigureLayout layout) {
		switch (layout.projection) {
			case Graphics3D.COMMAND_PARALLEL_SCALE: {
				int sx = layout.scaleX;
				int sy = layout.scaleY;
				render.setOrthographicScale(sx, sy);
				break;
			}
			case Graphics3D.COMMAND_PARALLEL_SIZE: {
				int w = layout.parallelWidth;
				int h = layout.parallelHeight;
				render.setOrthographicWH(w, h);
				break;
			}
			case Graphics3D.COMMAND_PERSPECTIVE_FOV: {
				int near = layout.near;
				int far = layout.far;
				int angle = layout.angle;
				render.setPerspectiveFov(near, far, angle);
				break;
			}
			case Graphics3D.COMMAND_PERSPECTIVE_WH: {
				int w = layout.perspectiveWidth;
				int h = layout.perspectiveHeight;
				int near = layout.near;
				int far = layout.far;
				render.setPerspectiveWH(near, far, w, h);
				break;
			}
		}
	}

	static void setAffineArray(Render render, AffineTrans[] affineArray) {
		if (affineArray != null) {
			int len = affineArray.length;
			float[] transArray = new float[len * 12];
			for (int i = 0; i < len; i++) {
				getViewTrans(affineArray[i], transArray, i);
			}
			render.setViewTransArray(transArray);
		}
	}
}