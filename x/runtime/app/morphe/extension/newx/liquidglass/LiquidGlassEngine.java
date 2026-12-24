/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches/pull/6768
 *
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.morphe.extension.newx.liquidglass;

// Nesquik adaptation for X. Haze supplies the sampled layer and keeps ownership
// of its RenderNodes. Only the optical pass is replaced, never the foreground.
import android.graphics.BlendMode;
import android.graphics.RenderEffect;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import java.util.Arrays;

public final class LiquidGlassEngine {
    private static final String LIQUID_GLASS_AGSL = """
            uniform shader content;
            uniform float2 nodeSize;
            uniform float2 origin;
            uniform float2 size;
            uniform float2 topBotRadii;
            uniform float dockedBottom;
            uniform float shift;
            uniform float band;
            uniform float disp;
            uniform float gloss;
            uniform float isDark;
            uniform float tintAlpha;
            uniform float3 tintColor;
            uniform float rimScale;
            uniform float saturation;
            uniform float4 indRect;
            uniform float indRadius;
            uniform float indAlpha;
            uniform float indZoom;
            uniform float shadowAlpha;
            uniform float shadowBlur;
            uniform float shadowOffsetY;
            uniform float density;
            uniform float hasBackdrop;
            uniform float stretchHint;
            uniform float dimAmount;
            uniform float alphaMul;
            uniform float badgeMode;
            uniform float3 touchData;
            uniform float lensMode;

            float sdRoundedBox(float2 p, float2 halfSize, float2 tb, float dockBot) {
                float r = (p.y < 0.0) ? tb.x : tb.y;
                float2 q = abs(p) - halfSize + float2(r);
                float d = length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
                if (dockBot > 0.5 && p.y > 0.0) {
                    float dSides = abs(p.x) - halfSize.x;
                    d = max(dSides, -1000.0);
                    float cornerZone = halfSize.y - tb.y;
                    if (p.y <= cornerZone) {
                        d = dSides;
                    }
                }
                return d;
            }

            float2 boxNormal(float2 p, float2 halfSize, float2 tb, float dockBot) {
                float eps = 1.0;
                float dx = sdRoundedBox(p + float2(eps, 0.0), halfSize, tb, dockBot)
                         - sdRoundedBox(p - float2(eps, 0.0), halfSize, tb, dockBot);
                float dy = sdRoundedBox(p + float2(0.0, eps), halfSize, tb, dockBot)
                         - sdRoundedBox(p - float2(0.0, eps), halfSize, tb, dockBot);
                float2 g = float2(dx, dy);
                float len = length(g);
                return len > 1e-4 ? g / len : float2(0.0, -1.0);
            }

            float sdPill(float2 p, float2 halfSize, float r) {
                float2 q = abs(p) - halfSize + float2(r);
                return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
            }

            float2 pillNormal(float2 p, float2 halfSize, float r) {
                float eps = 1.0;
                float dx = sdPill(p + float2(eps, 0.0), halfSize, r)
                         - sdPill(p - float2(eps, 0.0), halfSize, r);
                float dy = sdPill(p + float2(0.0, eps), halfSize, r)
                         - sdPill(p - float2(0.0, eps), halfSize, r);
                float2 g = float2(dx, dy);
                float len = length(g);
                return len > 1e-4 ? g / len : float2(0.0, -1.0);
            }

            half3 boostSat(half3 c, float sat) {
                half luma = dot(c, half3(0.2126, 0.7152, 0.0722));
                return clamp(mix(half3(luma), c, half(sat)), half3(0.0), half3(1.0));
            }

            // Exact Snell's Law lateral deviation tan(theta_i - theta_t) for real thick glass (NaN-safe).
            float snellBend(float sinI, float cosI, float ior) {
                float sinT = sinI / max(ior, 1.01);
                float cosT = sqrt(max(0.01, 1.0 - sinT * sinT));
                return clamp((sinI * cosT - cosI * sinT) / max(cosI * cosT + sinI * sinT, 0.28), 0.0, 2.35);
            }

            half3 sampleRgb(float2 uv) {
                float2 c = clamp(uv, float2(0.5), nodeSize - float2(0.5));
                half4 s = content.eval(c);
                return s.a > 0.001 ? clamp(s.rgb / s.a, half3(0.0), half3(1.0)) : half3(0.0);
            }

            half4 main(float2 coord) {
                float2 halfSize = size * 0.5;
                float2 center = origin + halfSize;
                float2 p = coord - center;
                float d = sdRoundedBox(p, halfSize, topBotRadii, dockedBottom);

                // Smooth outer ambient shadow for delicate floating depth.
                if (d > 0.85 * density) {
                    if (shadowAlpha <= 0.001) {
                        return half4(0.0);
                    }
                    float sd = sdRoundedBox(
                            p - float2(0.0, shadowOffsetY),
                            halfSize + float2(0.8 * density),
                            topBotRadii + float2(0.8 * density),
                            dockedBottom
                    );
                    float sf = 1.0 - smoothstep(-1.5 * density, max(shadowBlur, 1.0), sd);
                    float sa = sf * sf * sf * shadowAlpha * alphaMul;
                    return half4(half3(0.0), half(sa));
                }

                // Softly feathered continuous silhouette edge (organic, no harsh cutoff).
                float cov = 1.0 - smoothstep(-0.85 * density, 0.75 * density, d);
                float2 n = boxNormal(p, halfSize, topBotRadii, dockedBottom);

                float safeBand = max(band, 1.0);
                float u = clamp(-d / safeBand, 0.0, 1.0);
                float edgeFactor = 1.0 - u;

                // Touch-reactive meniscus glow/swell so pressing the navbar edge reacts like live liquid glass.
                float touchSpot = 0.0;
                if (touchData.z > 0.001) {
                    float tDist = length(coord - touchData.xy);
                    float tRad = max(32.0 * density, min(size.x, size.y) * 0.85);
                    touchSpot = (1.0 - smoothstep(0.0, tRad, tDist)) * touchData.z;
                }

                // Real thick-glass Snell's Law optics + Cauchy IOR dispersion + Schlick Fresnel (zero pow(0, y)).
                // Flat optical interior smoothly steepens along the curved meniscus bevel to bend and wrap edges.
                float domeZ = sqrt(max(0.0, 1.0 - edgeFactor * edgeFactor));
                float slope = edgeFactor / max(domeZ, 0.24);
                float sinI = clamp(slope * inversesqrt(1.0 + slope * slope), 0.0, 0.96);
                float cosI = sqrt(max(0.001, 1.0 - sinI * sinI));
                float omc = 1.0 - cosI;
                float omc2 = omc * omc;
                float fresnel = 0.04 + 0.96 * omc2 * omc2 * omc + touchSpot * 0.14;

                float bevelW = edgeFactor * edgeFactor * (0.35 + 0.65 * edgeFactor);
                float bodyPull = mix(0.022, 0.002, step(140.0 * density, size.y));
                // Nesquik: a clear center and stronger magnification during contact.
                float lensPull = (0.095 + 0.155 * touchData.z - 0.035 * stretchHint)
                               * smoothstep(0.0, 5.0 * density, shift);
                float pullY = mix(bodyPull, lensPull, lensMode);
                // Keep wide capsules optically isotropic with circular/oval droplets (no horizontal over-stretch).
                float pullX = pullY * min(1.0, (halfSize.y * 1.45) / max(halfSize.x, 1.0));
                float2 baseUv = coord - p * float2(pullX, pullY);

                float opticalThick = shift * (1.48 + touchSpot * 0.22) * bevelW;
                // Natural crown-glass Cauchy IOR spread scaled by the user's Dispersion slider.
                float iorBase = 1.52;
                float iorSpread = clamp(disp / max(shift, 1.0) * 0.48, 0.0, 0.14);
                float edgeRefract = opticalThick * snellBend(sinI, cosI, iorBase);
                float edgeB = opticalThick * snellBend(sinI, cosI, iorBase + iorSpread);
                float edgeR = opticalThick * snellBend(sinI, cosI, max(1.04, iorBase - iorSpread));
                // Preserve the neutral center. Split the live samples only in the curved rim.
                float fringe = lensMode * disp * (0.45 + 0.60 * touchData.z)
                             * smoothstep(0.18, 0.96, edgeFactor);
                edgeB += fringe;
                edgeR -= fringe;
                float spreadPx = (edgeB - edgeR) * 0.5;

                half3 glassRgb;
                half localLuma = half(0.0);
                if (hasBackdrop > 0.5) {
                    if (spreadPx > 0.04) {
                        // 5-tap Cauchy spectral dispersion driven by real Snell refraction angles:
                        // blue bends more than red; flat regions stay 100% colorless and crisp.
                        float edgeC = (edgeRefract + edgeB) * 0.5;
                        float edgeO = (edgeRefract + edgeR) * 0.5;
                        half3 cB = sampleRgb(baseUv - n * edgeB);
                        half3 cC = sampleRgb(baseUv - n * edgeC);
                        half3 cG = sampleRgb(baseUv - n * edgeRefract);
                        half3 cO = sampleRgb(baseUv - n * edgeO);
                        half3 cR = sampleRgb(baseUv - n * edgeR);
                        half r = cR.r * half(0.60) + cO.r * half(0.40);
                        half g = cG.g * half(0.56) + cO.g * half(0.22) + cC.g * half(0.22);
                        half b = cB.b * half(0.60) + cC.b * half(0.40);
                        glassRgb = boostSat(half3(r, g, b), min(saturation, 1.32));
                        localLuma = dot(cG, half3(0.2126, 0.7152, 0.0722));
                    } else {
                        half3 centerRgb = sampleRgb(baseUv - n * edgeRefract);
                        localLuma = dot(centerRgb, half3(0.2126, 0.7152, 0.0722));
                        glassRgb = boostSat(centerRgb, min(saturation, 1.32));
                    }
                    if (dimAmount > 0.001) {
                        glassRgb *= half(1.0 - clamp(dimAmount, 0.0, 0.85));
                    }
                } else {
                    glassRgb = half3(tintColor);
                }

                // Local luminance adaptivity: subtly adapt smoked/frosted balance per region.
                float localDark = mix(isDark, clamp(1.0 - float(localLuma) * 1.12, 0.0, 1.0), 0.38 * hasBackdrop);

                float adaptiveTint = tintAlpha;
                if (hasBackdrop < 0.5) {
                    adaptiveTint = clamp(tintAlpha, 0.18, 0.54);
                }
                glassRgb = mix(glassRgb, half3(tintColor), half(adaptiveTint));

                // Minimal optical clarity balance without milky haze.
                if (hasBackdrop > 0.5 && badgeMode < 0.5 && lensMode < 0.5) {
                    float lightLift = (0.02 + 0.03 * edgeFactor) * (1.0 - localDark);
                    glassRgb = mix(glassRgb, half3(0.98, 0.99, 1.0), half(lightLift));
                }

                // Very subtle inner thickness depth along curved glass edges (none on clear lens).
                float innerShade = (1.0 - smoothstep(0.0, 5.5 * density, -d)) * smoothstep(-0.5 * density, 1.5 * density, -d);
                float shadeAmt = mix(0.015, 0.045, localDark) * innerShade * (1.0 - 0.5 * badgeMode) * (1.0 - lensMode);
                glassRgb = mix(glassRgb, half3(0.0), half(shadeAmt));

                // Optional nested frosted glass pill bubble (used by navbar active tab).
                if (indAlpha > 0.01) {
                    float2 indSize = indRect.zw - indRect.xy;
                    float2 indHalf = indSize * 0.5;
                    float2 indCenter = indRect.xy + indHalf;
                    float2 ip = coord - indCenter;
                    float id = sdPill(ip, indHalf, indRadius);

                    // Soft diffused ambient shadow grounding the bubble inside the capsule.
                    if (id > -1.0 && id < 10.0 * density) {
                        float idS = sdPill(ip - float2(0.0, 1.8 * density), indHalf, indRadius);
                        float bs = (1.0 - smoothstep(-1.5 * density, 8.5 * density, idS))
                                * mix(0.08, 0.20, localDark) * indAlpha;
                        glassRgb = mix(glassRgb, half3(0.0), half(bs));
                    }

                    if (id <= 0.65 * density) {
                        float icov = (1.0 - smoothstep(-0.75 * density, 0.65 * density, id)) * indAlpha;
                        float2 inorm = pillNormal(ip, indHalf, indRadius);
                        float indBand = max(min(indHalf.x, indHalf.y) * 0.85, 1.0);
                        float iu = clamp(-id / indBand, 0.0, 1.0);
                        float iEdge = 1.0 - iu;

                        half3 bubbleRgb = glassRgb;
                        if (hasBackdrop > 0.5 && indZoom > 0.5) {
                            float iDomeZ = sqrt(max(0.0, 1.0 - iEdge * iEdge));
                            float iSlope = iEdge / max(iDomeZ, 0.24);
                            float iSinI = clamp(iSlope * inversesqrt(1.0 + iSlope * iSlope), 0.0, 0.96);
                            float iCosI = sqrt(max(0.001, 1.0 - iSinI * iSinI));
                            float iBevel = iEdge * iEdge * (0.35 + 0.65 * iEdge);
                            float zoomFactor = 0.072 + 0.025 * stretchHint;
                            float iThick = shift * 1.28 * iBevel;
                            float iRefract = iThick * snellBend(iSinI, iCosI, iorBase);
                            float iEdgeB = iThick * snellBend(iSinI, iCosI, iorBase + iorSpread * 0.95);
                            float iEdgeR = iThick * snellBend(iSinI, iCosI, max(1.04, iorBase - iorSpread * 0.95));
                            float2 magUv = indCenter + ip * (1.0 - zoomFactor);
                            if ((iEdgeB - iEdgeR) * 0.5 > 0.04) {
                                half3 bB = sampleRgb(magUv - inorm * iEdgeB);
                                half3 bC = sampleRgb(magUv - inorm * ((iRefract + iEdgeB) * 0.5));
                                half3 bG = sampleRgb(magUv - inorm * iRefract);
                                half3 bO = sampleRgb(magUv - inorm * ((iRefract + iEdgeR) * 0.5));
                                half3 bR = sampleRgb(magUv - inorm * iEdgeR);
                                half rr = bR.r * half(0.60) + bO.r * half(0.40);
                                half gg = bG.g * half(0.56) + bO.g * half(0.22) + bC.g * half(0.22);
                                half bb = bB.b * half(0.60) + bC.b * half(0.40);
                                bubbleRgb = boostSat(half3(rr, gg, bb), min(saturation, 1.28));
                            } else {
                                bubbleRgb = boostSat(sampleRgb(magUv - inorm * iRefract), min(saturation, 1.28));
                            }
                            bubbleRgb = mix(bubbleRgb, half3(tintColor), half(adaptiveTint * 0.35));
                        }

                        // Crystal-clear Apple translucent tint inside the active tab bubble matching the droplet.
                        float bFill = mix(0.08, 0.05, localDark);
                        half3 bTint = mix(half3(1.0), half3(0.96, 0.97, 0.99), half(localDark));
                        bubbleRgb = mix(bubbleRgb, bTint, half(bFill));

                        // Crisp diagonal Fresnel specular catchlights matching the lifted droplet lens.
                        float indTopRel = clamp((coord.y - indRect.y) / max(indSize.y, 1.0), 0.0, 1.0);
                        float bDome = 1.0 - smoothstep(0.0, 0.38, indTopRel);
                        bubbleRgb = mix(bubbleRgb, half3(1.0), half(bDome * bDome * mix(0.22, 0.14, localDark) * gloss));

                        float bContour = 1.0 - smoothstep(0.0, 0.90 * density, abs(id + 0.50 * density));
                        bubbleRgb = mix(bubbleRgb, half3(0.08, 0.10, 0.14), half(bContour * mix(0.09, 0.0, localDark) * rimScale));

                        float bSpecW = 1.25 * density;
                        float bSpecMask = 1.0 - smoothstep(0.0, bSpecW, abs(id + 0.85 * density));
                        float bTopArc = clamp(dot(inorm, float2(-0.34, -0.94)), 0.0, 1.0);
                        float bBotArc = clamp(dot(inorm, float2(0.32, 0.95)), 0.0, 1.0);
                        float bEnd = abs(inorm.x);
                        float bSpecInt = (0.14 + 0.62 * bTopArc * bTopArc + 0.44 * bBotArc * bBotArc + 0.18 * bEnd * bEnd)
                                * mix(0.76, 0.54, localDark) * gloss * rimScale;
                        bubbleRgb = mix(bubbleRgb, half3(1.0), half(clamp(bSpecMask * bSpecInt, 0.0, 0.72)));

                        float bInnerGlass = (1.0 - smoothstep(0.0, 3.6 * density, -id))
                                * (0.12 + 0.35 * clamp(dot(inorm, float2(-0.28, -0.96)) * 0.5 + 0.5, 0.0, 1.0)
                                        + 0.25 * clamp(dot(inorm, float2(0.28, 0.96)), 0.0, 1.0));
                        bubbleRgb = mix(bubbleRgb, half3(0.98, 0.99, 1.0),
                                half(clamp(bInnerGlass * mix(0.16, 0.11, localDark) * gloss * rimScale, 0.0, 0.22)));

                        glassRgb = mix(glassRgb, clamp(bubbleRgb, half3(0.0), half3(1.0)), half(icov));
                    }
                }

                // Apply interactive touch glow when pressed.
                if (touchSpot > 0.001) {
                    glassRgb = mix(glassRgb, half3(1.0), half(touchSpot * mix(0.16, 0.11, localDark)));
                }

                // Unified specular glass top reflection & soft bottom bounce across all surfaces.
                float relY = clamp((coord.y - origin.y) / max(size.y, 1.0), 0.0, 1.0);
                float softTopDome = 1.0 - smoothstep(0.0, mix(0.36, 0.44, badgeMode), relY);
                float topGlow = softTopDome * softTopDome
                        * mix(mix(0.22, 0.13, localDark), 0.11, badgeMode) * gloss;
                glassRgb = mix(glassRgb, half3(1.0), half(clamp(topGlow, 0.0, 0.30)));

                if (dockedBottom < 0.5) {
                    float botT = smoothstep(0.70, 1.0, relY);
                    float botBounce = botT * botT
                            * mix(mix(0.17, 0.095, localDark), 0.07, badgeMode) * gloss;
                    half3 bounceTint = mix(half3(1.0, 0.99, 0.98), half3(0.92, 0.94, 0.98), half(localDark));
                    glassRgb += bounceTint * half(botBounce);
                }

                // Unified Apple Liquid Glass Fresnel rim: faint light-mode contour, crisp diagonal specular arcs,
                // and delicate internal glass thickness sheen across navbar, menus, badges, and sliding lens.
                float rimGlowContrib = 0.0;
                if (rimScale > 0.01) {
                    float topDir = clamp(dot(n, float2(-0.28, -0.96)) * 0.5 + 0.5, 0.0, 1.0);
                    float botDir = clamp(dot(n, float2(0.28, 0.96)), 0.0, 1.0);
                    float endDir = abs(n.x);

                    // Subtle inner contour definition so clear glass reads cleanly on bright backgrounds.
                    float edgeLine = 1.0 - smoothstep(0.0, mix(0.95, 0.75, badgeMode) * density, abs(d + 0.55 * density));
                    float darkEdgeAlpha = mix(0.09, 0.0, localDark) * (1.0 - 0.35 * badgeMode) * rimScale;
                    glassRgb = mix(glassRgb, half3(0.08, 0.10, 0.14), half(edgeLine * darkEdgeAlpha));

                    // Crisp Fresnel-weighted diagonal specular catchlights + subtle grazing caustic boost.
                    float specW = mix(1.35, 0.95, badgeMode) * density;
                    float specMask = 1.0 - smoothstep(0.0, specW, abs(d + mix(0.95, 0.65, badgeMode) * density));
                    float topArc = clamp(dot(n, float2(-0.34, -0.94)), 0.0, 1.0);
                    float botArc = clamp(dot(n, float2(0.32, 0.95)), 0.0, 1.0);
                    float specInt = (0.12 + 0.64 * topArc * topArc + 0.44 * botArc * botArc + 0.16 * endDir * endDir
                            + fresnel * 0.55 + touchSpot * 0.20)
                            * mix(mix(0.80, 0.56, localDark), 0.44, badgeMode) * gloss * rimScale;
                    float rimBlend = clamp(specMask * specInt, 0.0, 0.78);
                    glassRgb = mix(glassRgb, half3(1.0), half(rimBlend));

                    // Grazing Fresnel internal reflection & delicate caustic glow gathering in the curved glass edge.
                    float caustic = botArc * botArc * fresnel * mix(0.28, 0.18, localDark) * gloss * rimScale;
                    float innerW = mix(4.2, 2.4, badgeMode) * density;
                    float innerGlass = (1.0 - smoothstep(0.0, innerW, -d)) * (0.10 + 0.34 * topDir + 0.24 * botDir + fresnel * 0.45);
                    glassRgb = mix(glassRgb, half3(0.98, 0.99, 1.0),
                            half(clamp(innerGlass * mix(mix(0.18, 0.12, localDark), 0.10, badgeMode) * gloss * rimScale + caustic, 0.0, 0.28)));
                    rimGlowContrib = max(rimBlend, topGlow * 0.45);
                }

                glassRgb = clamp(glassRgb, half3(0.0), half3(1.0));
                float outAlpha = hasBackdrop > 0.5
                        ? 1.0
                        : clamp(adaptiveTint + rimGlowContrib * 0.38 + touchSpot * 0.10, 0.0, 0.92);
                float finalA = cov * outAlpha * alphaMul;

                float bgShadowA = 0.0;
                if (shadowAlpha > 0.001) {
                    float sdEdge = sdRoundedBox(
                            p - float2(0.0, shadowOffsetY),
                            halfSize + float2(0.8 * density),
                            topBotRadii + float2(0.8 * density),
                            dockedBottom
                    );
                    float sfEdge = 1.0 - smoothstep(-1.5 * density, max(shadowBlur, 1.0), sdEdge);
                    bgShadowA = sfEdge * sfEdge * sfEdge * shadowAlpha * alphaMul * (1.0 - finalA);
                }

                float totalA = clamp(finalA + bgShadowA, 0.0, 1.0);
                return half4(glassRgb * half(finalA), half(totalA));
            }
            """;

    private static final String[] UNIFORMS = {
            "nodeSize", "origin", "size", "topBotRadii", "dockedBottom", "shift", "band", "disp", "gloss", "isDark",
            "tintAlpha", "tintColor", "rimScale", "saturation", "indRect", "indRadius", "indAlpha", "indZoom",
            "shadowAlpha", "shadowBlur", "shadowOffsetY", "density", "hasBackdrop", "stretchHint", "dimAmount",
            "alphaMul", "badgeMode", "touchData", "lensMode"
    };
    private static final int[] UNIFORM_SIZES = {
            2, 2, 2, 2, 1, 1, 1, 1, 1, 1,
            1, 3, 1, 1, 4, 1, 1, 1,
            1, 1, 1, 1, 1, 1, 1,
            1, 1, 3, 1
    };
    private static final int UNIFORM_VALUES = Arrays.stream(UNIFORM_SIZES).sum();

    // Separate immutable effects keep their own uniforms and input chains.
    private final Pass base = new Pass(), lens = new Pass();
    private RenderEffect lastBase, lastLens, combined;
    private boolean singlePass;

    RenderEffect effect(float[] bar, float[] droplet, float blurRadius) {
        RenderEffect background=base.render(bar,blurRadius);
        if (droplet==null || singlePass) return background;
        try {
            RenderEffect foreground=lens.render(droplet,0);
            if (background!=lastBase || foreground!=lastLens) {
                combined=RenderEffect.createBlendModeEffect(background,foreground,BlendMode.SRC_OVER);
                lastBase=background;
                lastLens=foreground;
            }
            return combined;
        } catch (RuntimeException | LinkageError e) {
            singlePass=true;
            android.util.Log.w("NesquikGlass","Press lens disabled",e);
            return background;
        }
    }

    boolean canLift() { return !singlePass; }

    private static final class Pass {
        private RuntimeShader shader;
        // Reuse the uniform buffers across frames, including a continuous drag.
        private final float[][] uniforms = new float[UNIFORMS.length][];
        private RenderEffect last;
        private float[] previous;
        private float previousBlur;

        RenderEffect render(float[] values, float blurRadius) {
            if (last != null && previousBlur == blurRadius && Arrays.equals(previous, values)) return last;
            if (values.length != UNIFORM_VALUES) throw new IllegalArgumentException("Invalid glass uniforms");
            if (shader == null) shader = new RuntimeShader(LIQUID_GLASS_AGSL);
            RuntimeShader liquid = shader;
            int offset = 0;
            for (int i = 0; i < UNIFORMS.length; i++) {
                final int end = offset + UNIFORM_SIZES[i];
                float[] buffer=uniforms[i];
                if (buffer==null) uniforms[i]=buffer=new float[UNIFORM_SIZES[i]];
                System.arraycopy(values,offset,buffer,0,buffer.length);
                liquid.setFloatUniform(UNIFORMS[i],buffer);
                offset = end;
            }
            RenderEffect effect = RenderEffect.createRuntimeShaderEffect(liquid, "content");
            last = blurRadius <= 0 ? effect : RenderEffect.createChainEffect(effect,
                    RenderEffect.createBlurEffect(blurRadius, blurRadius, Shader.TileMode.CLAMP));
            previous = values;
            previousBlur = blurRadius;
            return last;
        }
    }
}
