"""Generates the detailed colossus model (Java) and its HD textures from one spec so UVs always match."""
import math, os, sys, random
import numpy as np
from PIL import Image

ROOT = sys.argv[1]
JAVA = f"{ROOT}/src/client/java/com/colossalsiege/client/render/ColossusModel.java"
TEX = f"{ROOT}/src/main/resources/assets/colossalsiege/textures/entity"
TW, TH = 128, 128   # declared texture size (model units)
S = 4               # texels per unit -> 512x512 images

# ------------------------------------------------------------------ spec
# part: name, parent, pivot(rel), rot(pitch,yaw,roll), boxes[(x,y,z,w,h,d,material,tag)]
P = []
def part(name, parent, pivot, rot=(0, 0, 0), boxes=()):
    P.append(dict(name=name, parent=parent, pivot=pivot, rot=rot, boxes=list(boxes)))

part("hips", "root", (0, 8.5, 0), boxes=[(-3.9, 0, -2.5, 7.8, 2.6, 5.0, "skin", "pelvis")])
part("waist", "hips", (0, 0.2, 0), boxes=[(-3.4, -4.4, -2.3, 6.8, 4.6, 4.6, "skin", "abdomen")])
part("chest", "waist", (0, -4.2, 0), boxes=[
    (-4.6, -6.6, -2.7, 9.2, 6.6, 5.4, "skin", "ribcage"),
    (-4.4, -6.1, -3.2, 4.3, 2.9, 0.6, "skin", "pec"),
    (0.1, -6.1, -3.2, 4.3, 2.9, 0.6, "skin", "pec"),
    (-3.3, -7.3, -1.9, 6.6, 0.8, 3.4, "skin", "traps"),
    (-4.2, -6.3, 2.5, 8.4, 4.8, 0.5, "skin", "lats"),
])
part("neck", "chest", (0, -6.9, -0.2), boxes=[(-1.65, -2.1, -1.65, 3.3, 2.3, 3.3, "skin", "neck")])
part("head", "neck", (0, -1.9, 0), boxes=[
    (-3.0, -6.2, -3.1, 6.0, 5.0, 6.4, "skin", "skull"),
    (-2.75, -1.25, -3.0, 5.5, 1.25, 5.6, "skin", "maxilla"),
    (-3.05, -4.35, -3.5, 6.1, 0.7, 0.5, "skin", "brow"),
    (-0.55, -3.75, -3.75, 1.1, 1.9, 0.8, "skin", "nose"),
    (-0.75, -2.15, -3.95, 1.5, 0.55, 0.9, "skin", "nosetip"),
    (-2.95, -2.7, -3.3, 1.4, 1.0, 0.35, "skin", "cheek"),
    (1.55, -2.7, -3.3, 1.4, 1.0, 0.35, "skin", "cheek"),
    (-3.4, -3.9, -0.6, 0.45, 1.9, 1.3, "skin", "ear"),
    (2.95, -3.9, -0.6, 0.45, 1.9, 1.3, "skin", "ear"),
    (-2.05, -0.95, -3.28, 4.1, 0.75, 0.35, "teeth", "upperteeth"),
    (-3.25, -6.65, -3.35, 6.5, 1.25, 6.9, "hair", "haircap"),
    (-3.25, -5.5, 2.75, 6.5, 3.6, 0.9, "hair", "hairback"),
    (-3.45, -5.5, -2.4, 0.5, 2.4, 5.2, "hair", "hairside"),
    (2.95, -5.5, -2.4, 0.5, 2.4, 5.2, "hair", "hairside"),
])
part("jaw", "head", (0, -1.0, 0.8), (0.06, 0, 0), boxes=[
    (-2.6, 0, -3.8, 5.2, 1.5, 4.8, "skin", "jaw"),
    (-1.95, -0.6, -3.62, 3.9, 0.65, 0.35, "teeth", "lowerteeth"),
    (-1.25, 0.85, -4.0, 2.5, 0.8, 0.5, "skin", "chin"),
])
for side, sx in (("R", -1), ("L", 1)):
    m = lambda x, w: (x if sx < 0 else -x - w)   # mirror a box's x range
    part(f"arm{side}", "chest", (5.0 * sx, -6.0, 0), (0, 0, 0.1 * sx), boxes=[
        (m(-2.0, 3.2), -1.0, -1.8, 3.2, 3.0, 3.6, "skin", "deltoid"),
        (m(-1.6, 2.8), 0, -1.4, 2.8, 6.2, 2.8, "skin", "upperarm"),
    ])
    part(f"forearm{side}", f"arm{side}", (-0.2 * -sx * -1 if False else -0.2 * (1 if sx < 0 else -1), 6.2, 0), (-0.12, 0, 0), boxes=[
        (m(-1.35, 2.6), 0, -1.35, 2.6, 5.6, 2.6, "skin", "forearm"),
    ])
    part(f"hand{side}", f"forearm{side}", (0, 5.6, 0), boxes=[
        (m(-1.2, 2.3), 0, -1.4, 2.3, 2.0, 2.8, "skin", "palm"),
    ])
    part(f"fingers{side}", f"hand{side}", (0, 2.0, 0), (0.15, 0, 0), boxes=[
        (m(-1.15, 2.2), 0, -1.35, 2.2, 2.1, 2.6, "skin", "fingers"),
    ])
    part(f"thumb{side}", f"hand{side}", (0, 0.7, -1.4), (-0.35, 0, 0), boxes=[
        (m(-0.4, 0.8), 0, -0.5, 0.8, 1.7, 0.85, "skin", "thumb"),
    ])
    part(f"thigh{side}", "hips", (2.0 * sx, 2.2, 0), boxes=[
        (m(-1.8, 3.6), 0, -1.9, 3.6, 6.8, 3.8, "skin", "thigh"),
    ])
    part(f"shin{side}", f"thigh{side}", (0, 6.8, 0), boxes=[
        (m(-1.45, 2.9), 0, -1.5, 2.9, 5.6, 3.0, "skin", "shin"),
        (m(-1.2, 2.4), 0.6, 0.9, 2.4, 3.1, 1.0, "skin", "calf"),
    ])
    part(f"foot{side}", f"shin{side}", (0, 5.6, 0.3), boxes=[
        (m(-1.5, 3.0), 0, -3.55, 3.0, 0.92, 4.65, "skin", "foot"),
    ])

# ------------------------------------------------------------------ UV packing (shelf)
boxes = []
for p in P:
    for b in p["boxes"]:
        boxes.append(b)
def region(b):
    w, h, d = b[3], b[4], b[5]
    return math.ceil(2 * d + 2 * w) + 1, math.ceil(d + h) + 1
order = sorted(range(len(boxes)), key=lambda i: -region(boxes[i])[1])
uv = {}
x = y = shelf = 0
for i in order:
    rw, rh = region(boxes[i])
    if x + rw > TW:
        x, y, shelf = 0, y + shelf, 0
    uv[i] = (x, y)
    x += rw
    shelf = max(shelf, rh)
assert y + shelf <= TH, f"atlas overflow {y + shelf}"
box_uv = {}
k = 0
for pi, p in enumerate(P):
    for bi, b in enumerate(p["boxes"]):
        box_uv[(pi, bi)] = uv[k]
        k += 1

# ------------------------------------------------------------------ Java
def f(v): return f"{v:.3f}F"
lines = []
for pi, p in enumerate(P):
    parent = "root" if p["parent"] == "root" else p["parent"]
    builder = "ModelPartBuilder.create()"
    for bi, b in enumerate(p["boxes"]):
        u, v = box_uv[(pi, bi)]
        builder += f".uv({u}, {v}).cuboid({f(b[0])}, {f(b[1])}, {f(b[2])}, {f(b[3])}, {f(b[4])}, {f(b[5])})"
    px, py, pz = p["pivot"]
    rp, ry, rr = p["rot"]
    lines.append(f'        ModelPartData {p["name"]} = {parent}.addChild("{p["name"]}", {builder}, '
                 f'ModelTransform.of({f(px)}, {f(py)}, {f(pz)}, {f(rp)}, {f(ry)}, {f(rr)}));')
paths = []
def path_of(name):
    chain = []
    while name != "root":
        chain.append(name)
        name = next(p for p in P if p["name"] == name)["parent"]
    return list(reversed(chain))
for p in P:
    getter = "root" + "".join(f'.getChild("{n}")' for n in path_of(p["name"]))
    paths.append(f'        this.{p["name"]} = {getter};')
fields = "\n".join(f"    private final ModelPart {p['name']};" for p in P)

java = f'''package com.colossalsiege.client.render;

import com.colossalsiege.entity.AbstractColossusEntity;
import com.colossalsiege.entity.BehemothColossusEntity;
import com.colossalsiege.entity.ColossusEntity;
import com.colossalsiege.entity.ShifterColossusEntity;
import net.minecraft.client.model.*;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.util.math.MathHelper;

/**
 * Anatomical colossus model: {len(P)} jointed parts (hips, spine, neck, hinged jaw, shoulders, elbows,
 * wrists, fingers, knees, ankles) animated procedurally. GENERATED by tools/colossus_gen.py together with
 * the textures, so the UV layout always matches. Edit the generator, not this file's geometry.
 */
public class ColossusModel extends SinglePartEntityModel<AbstractColossusEntity> {{
    private final ModelPart root;
{fields}

    public ColossusModel(ModelPart root) {{
        this.root = root;
{chr(10).join(paths)}
    }}

    public static TexturedModelData getTexturedModelData() {{
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();
{chr(10).join(lines)}
        return TexturedModelData.of(data, {TW}, {TH});
    }}

    @Override
    public ModelPart getPart() {{
        return this.root;
    }}

    @Override
    public void setAngles(AbstractColossusEntity entity, float limbAngle, float limbDistance, float age, float headYaw, float headPitch) {{
        this.root.traverse().forEach(ModelPart::resetTransform);
        boolean erratic = entity instanceof ColossusEntity c && c.isErratic();
        boolean behemoth = entity instanceof BehemothColossusEntity;
        boolean shifter = entity instanceof ShifterColossusEntity;
        boolean crawler = entity instanceof ColossusEntity cc && cc.isCrawler();
        boolean blind = entity.isBlinded() && !crawler;

        // ---- walk cycle: long, heavy strides that slow down as the giant grows
        float stride = Math.max(1.0F, entity.getScale() * 0.45F);
        float t = limbAngle / stride * 0.6662F;
        float amp = Math.min(1.0F, limbDistance * 1.15F);
        float swing = MathHelper.cos(t) * amp;
        float swingOpp = MathHelper.cos(t + MathHelper.PI) * amp;

        this.thighR.pitch = swing * 0.75F;
        this.thighL.pitch = swingOpp * 0.75F;
        // knees bend while the leg travels forward, feet roll heel-to-toe
        this.shinR.pitch = Math.max(0.0F, MathHelper.sin(t)) * 1.0F * amp + 0.05F;
        this.shinL.pitch = Math.max(0.0F, MathHelper.sin(t + MathHelper.PI)) * 1.0F * amp + 0.05F;
        this.footR.pitch = -this.thighR.pitch - this.shinR.pitch * 0.6F + 0.05F;
        this.footL.pitch = -this.thighL.pitch - this.shinL.pitch * 0.6F + 0.05F;

        // body weight shifts from leg to leg
        this.hips.pivotY += Math.abs(MathHelper.cos(t)) * -0.45F * amp + 0.45F * amp;
        this.hips.roll = MathHelper.sin(t) * 0.05F * amp;
        this.hips.yaw = MathHelper.sin(t) * 0.12F * amp;
        this.waist.yaw = -this.hips.yaw * 0.6F;
        this.chest.yaw = -this.hips.yaw * 0.7F;
        this.waist.pitch = 0.08F + amp * 0.1F;

        // arms swing against the legs, elbows loose
        this.armR.pitch = swingOpp * 0.55F;
        this.armL.pitch = swing * 0.55F;
        this.forearmR.pitch = -0.2F - Math.max(0.0F, -swingOpp) * 0.5F;
        this.forearmL.pitch = -0.2F - Math.max(0.0F, -swing) * 0.5F;
        this.fingersR.pitch = 0.35F;
        this.fingersL.pitch = 0.35F;

        // ---- breathing and idle sway
        float breath = MathHelper.sin(age * 0.07F);
        this.chest.xScale = 1.0F + breath * 0.025F;
        this.chest.zScale = 1.0F + breath * 0.035F;
        this.chest.pitch -= breath * 0.015F;
        this.armR.roll += breath * 0.02F;
        this.armL.roll -= breath * 0.02F;

        // ---- head follows its prey; colossi tilt their heads unnervingly
        this.head.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE * 0.7F;
        this.neck.yaw = headYaw * MathHelper.RADIANS_PER_DEGREE * 0.3F;
        this.head.pitch = headPitch * MathHelper.RADIANS_PER_DEGREE * 0.8F;
        this.head.roll = MathHelper.sin(age * 0.021F) * 0.09F;
        this.jaw.pitch = 0.06F + (MathHelper.sin(age * 0.05F) * 0.5F + 0.5F) * 0.06F;

        // ---- attack: lunge and reach with an open hand that snaps shut
        float attack = this.handSwingProgress;
        if (attack > 0.0F) {{
            float reach = MathHelper.sin(attack * MathHelper.PI);
            this.armR.pitch = -1.9F * reach + this.armR.pitch * (1 - reach);
            this.armR.yaw = 0.25F * reach;
            this.forearmR.pitch = -0.15F * reach;
            this.fingersR.pitch = attack < 0.5F ? -0.4F : 1.4F;
            this.chest.yaw += 0.35F * reach;
            this.waist.pitch += 0.25F * reach;
            this.jaw.pitch = 0.45F * reach;
            if (shifter) {{
                this.fingersR.pitch = 1.6F; // a fist
                this.armR.pitch = -1.6F * reach;
                this.chest.yaw += 0.3F * reach;
            }}
        }}

        // ---- holding a victim: lift it to the mouth, jaw gaping wider and wider
        if (entity.getGrabbedId() != -1) {{
            float g = Math.min(1.0F, entity.clientGrabTicks / 25.0F);
            float bite = entity.clientGrabTicks > 35 ? (MathHelper.sin(entity.clientGrabTicks * 0.5F) * 0.5F + 0.5F) : 0.0F;
            this.armR.pitch = -2.2F * g;
            this.armR.yaw = 0.45F * g;
            this.armR.roll = 0.35F * g;
            this.forearmR.pitch = -1.25F * g;
            this.fingersR.pitch = 1.45F;
            this.thumbR.pitch = 0.6F;
            this.head.pitch = 0.2F * g;
            this.head.yaw = -0.3F * g;
            this.jaw.pitch = 0.35F + 0.55F * g * (0.6F + bite * 0.4F);
            this.waist.pitch += 0.12F * g;
        }}

        // ---- personalities
        if (erratic) {{
            // hunched, twitching, arms flailing
            this.waist.pitch += 0.4F;
            this.chest.pitch += 0.25F;
            this.head.pitch -= 0.5F;
            this.head.roll = MathHelper.sin(age * 0.9F) * 0.25F + MathHelper.sin(age * 0.23F) * 0.35F;
            this.armR.pitch += MathHelper.sin(age * 0.71F) * 0.5F - 0.3F;
            this.armL.pitch -= MathHelper.sin(age * 0.63F) * 0.5F + 0.3F;
            this.armR.roll += 0.3F;
            this.armL.roll -= 0.3F;
            this.jaw.pitch = Math.max(this.jaw.pitch, 0.25F + MathHelper.sin(age * 0.4F) * 0.1F);
        }}
        if (behemoth) {{
            this.chest.pitch += 0.05F;
            this.head.pitch += 0.1F;
            this.armR.roll += 0.12F;
            this.armL.roll -= 0.12F;
        }}
        if (blind) {{
            // clawing at its ruined eyes, head thrashing
            this.armR.pitch = -2.5F;
            this.armR.yaw = 0.55F;
            this.forearmR.pitch = -1.5F;
            this.armL.pitch = -2.4F;
            this.armL.yaw = -0.55F;
            this.forearmL.pitch = -1.6F;
            this.head.yaw += MathHelper.sin(age * 0.6F) * 0.35F;
            this.head.pitch += 0.25F;
            this.jaw.pitch = 0.5F;
        }}
        if (crawler) {{
            // on all fours: torso pitched flat, arms become front legs, head craned forward
            float lean = 1.35F;
            this.hips.pitch = lean;
            this.hips.pivotZ += 8.0F;
            this.hips.pivotY += 1.5F;
            this.thighR.pitch = -lean + swing * 0.9F;
            this.thighL.pitch = -lean + swingOpp * 0.9F;
            this.waist.pitch = 0.05F;
            this.waist.yaw = 0;
            this.chest.pitch = 0.1F;
            this.armR.pitch = -lean - 0.15F + swing * 0.8F;
            this.armL.pitch = -lean - 0.15F + swingOpp * 0.8F;
            this.armR.yaw = 0;
            this.armL.yaw = 0;
            this.armR.roll = 0.08F;
            this.armL.roll = -0.08F;
            this.forearmR.pitch = -Math.max(0.0F, MathHelper.sin(t)) * 0.6F * amp;
            this.forearmL.pitch = -Math.max(0.0F, MathHelper.sin(t + MathHelper.PI)) * 0.6F * amp;
            this.fingersR.pitch = 0.9F;
            this.fingersL.pitch = 0.9F;
            this.neck.pitch = -0.6F;
            this.head.pitch = -lean + 0.6F + headPitch * MathHelper.RADIANS_PER_DEGREE * 0.5F + MathHelper.sin(age * 0.5F) * 0.1F;
            this.jaw.pitch = 0.35F + MathHelper.sin(age * 0.3F) * 0.15F;
        }}
        if (shifter) {{
            switch (((ShifterColossusEntity) entity).getForm()) {{
                case FANG -> {{
                    // low, beast-like, oversized jaw and claws
                    this.waist.pitch += 0.35F;
                    this.head.pitch -= 0.35F;
                    this.jaw.xScale = 1.25F;
                    this.jaw.zScale = 1.35F;
                    this.fingersR.yScale = 1.8F;
                    this.fingersL.yScale = 1.8F;
                }}
                case HURLER -> {{
                    // arms that reach past its knees
                    this.armR.yScale = 1.3F;
                    this.armL.yScale = 1.3F;
                    this.waist.pitch += 0.3F;
                    this.chest.xScale *= 1.08F;
                }}
                case BULWARK -> {{
                    this.chest.xScale *= 1.15F;
                    this.chest.zScale *= 1.15F;
                    this.armR.xScale = 1.2F;
                    this.armR.zScale = 1.2F;
                    this.armL.xScale = 1.2F;
                    this.armL.zScale = 1.2F;
                    this.thighR.xScale = 1.15F;
                    this.thighL.xScale = 1.15F;
                }}
                default -> {{
                }}
            }}
        }}
        // severed arms are simply gone until they regrow
        this.armR.visible = !entity.hasWound(AbstractColossusEntity.WOUND_RIGHT_ARM);
        this.armL.visible = !entity.hasWound(AbstractColossusEntity.WOUND_LEFT_ARM);
        if (shifter && attack <= 0.0F) {{
            // guarded fighting stance
            this.armR.pitch = -0.6F + swingOpp * 0.3F;
            this.armL.pitch = -0.7F + swing * 0.3F;
            this.forearmR.pitch = -1.1F;
            this.forearmL.pitch = -1.2F;
            this.fingersR.pitch = 1.6F;
            this.fingersL.pitch = 1.6F;
            this.armR.yaw = 0.3F;
            this.armL.yaw = -0.3F;
        }}
    }}
}}
'''
os.makedirs(os.path.dirname(JAVA), exist_ok=True)
open(JAVA, "w").write(java)

# ------------------------------------------------------------------ texture painting
W, H = TW * S, TH * S

def noise(seed, scales=((4, .5), (12, .3), (40, .15), (128, .08))):
    rng = np.random.default_rng(seed)
    out = np.zeros((H, W))
    for cells, amp in scales:
        g = rng.random((cells + 1, cells + 1))
        img = Image.fromarray((g * 255).astype(np.uint8)).resize((W, H), Image.BICUBIC)
        out += (np.asarray(img) / 255.0 - 0.5) * amp
    return out

def faces(u, v, w, h, d):
    """Face rects in texels: name -> (x0, y0, x1, y1)."""
    r = lambda a, b, c, e: (round(a * S), round(b * S), round((a + c) * S), round((b + e) * S))
    return {
        "top": r(u + d, v, w, d), "bottom": r(u + d + w, v, w, d),
        "side1": r(u, v + d, d, h), "front": r(u + d, v + d, w, h),
        "side2": r(u + d + w, v + d, d, h), "back": r(u + 2 * d + w, v + d, w, h),
    }

FACE_LIGHT = {"top": 1.06, "bottom": 0.78, "side1": 0.95, "side2": 0.95, "front": 1.0, "back": 0.93}

class Painter:
    def __init__(self, seed):
        self.img = np.zeros((H, W, 4))
        self.n1 = noise(seed)
        self.n2 = noise(seed + 1, ((60, .6), (200, .4)))
        self.rng = np.random.default_rng(seed + 7)

    def rect(self, rect):
        x0, y0, x1, y1 = rect
        return slice(y0, y1), slice(x0, x1)

    def fill(self, rect, color, face, mottle=0.10, pores=0.05, ao=True, alpha=1.0):
        x0, y0, x1, y1 = rect
        if x1 <= x0 or y1 <= y0:
            return
        hh, ww = y1 - y0, x1 - x0
        yy, xx = np.mgrid[0:hh, 0:ww]
        c = np.array(color[:3], dtype=float)
        c = np.clip(c.mean() + (c - c.mean()) * 1.25, 0, 255)  # richer, less washed-out skin under game lighting
        lum = FACE_LIGHT[face] * (1 + self.n1[y0:y1, x0:x1] * mottle * 2 + self.n2[y0:y1, x0:x1] * pores)
        if ao:
            # soft occlusion toward edges and lower parts of side faces
            edge = np.minimum(np.minimum(xx, ww - 1 - xx), np.minimum(yy, hh - 1 - yy)) / max(1.0, S * 0.9)
            lum *= 0.9 + 0.1 * np.clip(edge, 0, 1)
            if face not in ("top", "bottom"):
                lum *= 1.0 - 0.10 * (yy / max(1, hh - 1))
        px = np.clip(c[None, None, :] * lum[..., None], 0, 255)
        self.img[y0:y1, x0:x1, :3] = px
        self.img[y0:y1, x0:x1, 3] = 255 * alpha

    def blend(self, x, y, color, a):
        if 0 <= x < W and 0 <= y < H:
            self.img[y, x, :3] = self.img[y, x, :3] * (1 - a) + np.array(color[:3]) * a
            self.img[y, x, 3] = max(self.img[y, x, 3], 255 * a)

    def ellipse(self, cx, cy, rx, ry, color, a=1.0, soft=0.0):
        for y in range(int(cy - ry - 2), int(cy + ry + 3)):
            for x in range(int(cx - rx - 2), int(cx + rx + 3)):
                dd = ((x + .5 - cx) / max(rx, .01)) ** 2 + ((y + .5 - cy) / max(ry, .01)) ** 2
                if dd <= 1:
                    k = a if soft == 0 else a * min(1, (1 - dd) / soft)
                    self.blend(x, y, color, k)

    def hline(self, x0, x1, y, color, a=1.0, wobble=0.0):
        for x in range(int(x0), int(x1)):
            yy = int(y + (math.sin(x * 0.7) * wobble if wobble else 0))
            self.blend(x, yy, color, a)

    def vline(self, x, y0, y1, color, a=1.0):
        for y in range(int(y0), int(y1)):
            self.blend(int(x), y, color, a)

    def shade_band(self, rect, frm, to, color, a, vertical=True):
        """Gradient band inside a face, frm/to as fractions (0 top/left .. 1)."""
        x0, y0, x1, y1 = rect
        if vertical:
            a0, a1 = y0 + (y1 - y0) * frm, y0 + (y1 - y0) * to
            for y in range(int(a0), int(a1)):
                k = a * (1 - abs((y - a0) / max(1, a1 - a0) * 2 - 1))
                for x in range(x0, x1):
                    self.blend(x, y, color, k)
        else:
            a0, a1 = x0 + (x1 - x0) * frm, x0 + (x1 - x0) * to
            for x in range(int(a0), int(a1)):
                k = a * (1 - abs((x - a0) / max(1, a1 - a0) * 2 - 1))
                for y in range(y0, y1):
                    self.blend(x, y, color, k)

    def save(self, path):
        Image.fromarray(self.img.astype(np.uint8), "RGBA").save(path)

def darker(c, k): return tuple(max(0, min(255, int(v * k))) for v in c[:3])
def lerp(a, b, t): return tuple(int(a[i] * (1 - t) + b[i] * t) for i in range(3))

def paint(style, seed, path):
    pt = Painter(seed)
    skin = style["skin"]
    hair = style.get("hair")
    teeth = style.get("teeth", (226, 214, 180))
    mouth = (92, 22, 26)
    for pi, p in enumerate(P):
        for bi, b in enumerate(p["boxes"]):
            u, v = box_uv[(pi, bi)]
            mat, tag = b[6], b[7]
            F = faces(u, v, b[3], b[4], b[5])
            for fname, rect in F.items():
                if mat == "hair":
                    if hair is None:
                        pt.fill(rect, skin, fname, alpha=0.0)
                        continue
                    pt.fill(rect, hair, fname, mottle=0.25, pores=0.6)
                    # strands
                    x0, y0, x1, y1 = rect
                    for _ in range((x1 - x0) * (y1 - y0) // 6 + 1):
                        x = pt.rng.integers(x0, max(x0 + 1, x1)); y = pt.rng.integers(y0, max(y0 + 1, y1))
                        L = pt.rng.integers(2, 7)
                        for i in range(L):
                            yy = y + i if fname != "top" else y
                            xx = x if fname != "top" else x + i
                            if x0 <= xx < x1 and y0 <= yy < y1:
                                pt.blend(xx, yy, darker(hair, 0.6 if pt.rng.random() < .5 else 1.4), 0.5)
                    continue
                if mat == "teeth":
                    pt.fill(rect, teeth, fname, mottle=0.06, pores=0.1)
                    x0, y0, x1, y1 = rect
                    if fname == "front":
                        n = 8 if tag == "upperteeth" else 7
                        for i in range(1, n):
                            pt.vline(x0 + (x1 - x0) * i / n, y0, y1, darker(teeth, 0.55), 0.8)
                        pt.hline(x0, x1, y0 if tag == "upperteeth" else y1 - 1, style.get("gum", (170, 80, 80)), 0.9)
                    continue
                col = skin
                if tag in ("palm", "fingers", "thumb", "foot") or tag in ("nosetip",):
                    col = lerp(skin, (215, 120, 110), 0.12)
                if tag in ("deltoid",) and style.get("muscle"):
                    col = darker(skin, 1.03)
                if tag == "jaw" and fname == "top" or tag == "maxilla" and fname == "bottom":
                    pt.fill(rect, mouth, fname, mottle=0.2)
                    continue
                pt.fill(rect, col, fname, mottle=style.get("mottle", 0.09))

            # ---------------- anatomical details per tag
            def R(n): return F[n]
            line = darker(skin, 0.72)
            hi = darker(skin, 1.12)
            if tag == "skull":
                x0, y0, x1, y1 = R("front")
                fw, fh = x1 - x0, y1 - y0
                eye_y = y0 + fh * 0.50
                big = style.get("eyes", 1.0)
                for ex in (0.27, 0.73):
                    cx = x0 + fw * ex
                    pt.ellipse(cx, eye_y + 1, fw * 0.16 * big, fh * 0.17 * big, darker(skin, 0.55), 0.7, soft=0.6)  # socket
                    pt.ellipse(cx, eye_y, fw * 0.12 * big, fh * 0.085 * big, style.get("sclera", (236, 232, 222)))
                    ir = fh * 0.075 * big
                    pt.ellipse(cx + (fw * 0.01), eye_y, ir, ir, style.get("iris", (70, 52, 40)))
                    pt.ellipse(cx + (fw * 0.01), eye_y, ir * 0.45, ir * 0.45, (12, 10, 10))
                    pt.blend(int(cx - ir * 0.3), int(eye_y - ir * 0.4), (255, 255, 255), 0.9)  # catchlight
                    pt.hline(cx - fw * 0.13 * big, cx + fw * 0.13 * big, eye_y - fh * 0.09 * big, darker(skin, 0.45), 0.9)  # lid
                    pt.ellipse(cx, eye_y + fh * 0.16, fw * 0.1, fh * 0.04, darker(skin, 0.75), 0.5, soft=0.8)  # bag
                # forehead creases
                for k in (0.18, 0.26):
                    pt.hline(x0 + fw * 0.2, x0 + fw * 0.8, y0 + fh * k, line, 0.35, wobble=0.6)
                # nape on the back of the skull base: reddish scar tissue
                bx0, by0, bx1, by1 = R("back")
                pt.shade_band(R("back"), 0.7, 1.0, (175, 70, 65), 0.35)
            if tag == "maxilla":
                x0, y0, x1, y1 = R("front")
                fw = x1 - x0
                lip = style.get("lip", lerp(skin, (180, 90, 85), 0.45))
                if style.get("lipless"):
                    pt.fill(R("front"), style.get("gum", (170, 80, 80)), "front", mottle=0.15)
                else:
                    pt.hline(x0 + fw * 0.08, x1 - fw * 0.08, y1 - 2, lip, 0.9)
                    pt.hline(x0 + fw * 0.08, x1 - fw * 0.08, y1 - 1, lip, 0.9)
                    # nasolabial folds
                    for side in (0.15, 0.85):
                        pt.vline(x0 + fw * side, y0, y1 - 1, line, 0.45)
            if tag == "jaw":
                x0, y0, x1, y1 = R("front")
                fw = x1 - x0
                if not style.get("lipless"):
                    lip = style.get("lip", lerp(skin, (180, 90, 85), 0.45))
                    pt.hline(x0 + fw * 0.12, x1 - fw * 0.12, y0, lip, 0.9)
                    pt.hline(x0 + fw * 0.12, x1 - fw * 0.12, y0 + 1, lip, 0.7)
                pt.shade_band(R("front"), 0.5, 1.0, darker(skin, 0.8), 0.4)
                for sname in ("side1", "side2"):
                    pt.shade_band(R(sname), 0.0, 0.5, darker(skin, 0.7), 0.3)
            if tag == "nose":
                pt.shade_band(R("side1"), 0.0, 1.0, darker(skin, 0.75), 0.4, vertical=False)
                pt.shade_band(R("side2"), 0.0, 1.0, darker(skin, 0.75), 0.4, vertical=False)
            if tag == "nosetip":
                x0, y0, x1, y1 = R("bottom")
                for cxr in (0.3, 0.7):
                    pt.ellipse(x0 + (x1 - x0) * cxr, y0 + (y1 - y0) * 0.5, 1.2, 1.0, (60, 30, 30), 0.9)
            if tag == "brow":
                pt.shade_band(R("front"), 0.5, 1.0, darker(skin, 0.7), 0.5)
                if hair is not None and not style.get("nobrows"):
                    x0, y0, x1, y1 = R("front")
                    for x in range(x0, x1):
                        if abs((x - x0) / (x1 - x0) - 0.5) > 0.08:
                            pt.blend(x, y0 + 1, darker(hair, 0.9), 0.8)
            if tag == "ear":
                for sname in ("side1", "side2"):
                    x0, y0, x1, y1 = R(sname)
                    pt.ellipse((x0 + x1) / 2, (y0 + y1) / 2, (x1 - x0) * 0.3, (y1 - y0) * 0.3, darker(skin, 0.6), 0.6, soft=0.7)
            if tag == "pec":
                pt.shade_band(R("front"), 0.75, 1.0, darker(skin, 0.6), 0.6)
                pt.shade_band(R("bottom"), 0.0, 1.0, darker(skin, 0.55), 0.6)
                x0, y0, x1, y1 = R("front")
                cx = x0 + (x1 - x0) * (0.6 if b[0] < 0 else 0.4)
                pt.ellipse(cx, y0 + (y1 - y0) * 0.62, 1.3, 1.1, lerp(skin, (150, 85, 80), 0.45), 0.7, soft=0.5)
            if tag == "ribcage":
                x0, y0, x1, y1 = R("front")
                fw, fh = x1 - x0, y1 - y0
                pt.vline(x0 + fw / 2, y0 + fh * 0.1, y1, line, 0.35)  # sternum
                for sname in ("side1", "side2"):
                    sx0, sy0, sx1, sy1 = R(sname)
                    for k in (0.45, 0.6, 0.75, 0.9):
                        pt.hline(sx0, sx1, sy0 + (sy1 - sy0) * k, line, 0.35, wobble=0.5)
                bx0, by0, bx1, by1 = R("back")
                pt.vline(bx0 + (bx1 - bx0) / 2, by0, by1, darker(skin, 0.68), 0.6)  # spine
                for sx in (0.3, 0.7):
                    pt.ellipse(bx0 + (bx1 - bx0) * sx, by0 + (by1 - by0) * 0.3, (bx1 - bx0) * 0.13, (by1 - by0) * 0.16, line, 0.25, soft=0.8)
            if tag == "abdomen":
                x0, y0, x1, y1 = R("front")
                fw, fh = x1 - x0, y1 - y0
                pt.vline(x0 + fw / 2, y0, y1, line, 0.45)
                if style.get("muscle", True):
                    for k in (0.3, 0.6):
                        pt.hline(x0 + fw * 0.25, x1 - fw * 0.25, y0 + fh * k, line, 0.35)
                    for sx in (0.25, 0.75):
                        pt.vline(x0 + fw * sx, y0, y1, line, 0.25)
                pt.ellipse(x0 + fw / 2, y0 + fh * 0.82, 1.4, 1.6, darker(skin, 0.45), 0.9)  # navel
                pt.vline(R("back")[0] + (R("back")[2] - R("back")[0]) / 2, R("back")[1], R("back")[3], darker(skin, 0.68), 0.55)
            if tag == "pelvis":
                x0, y0, x1, y1 = R("front")
                fw, fh = x1 - x0, y1 - y0
                # iliac lines (V shape)
                for i in range(int(fh)):
                    pt.blend(int(x0 + fw * 0.2 + i * 1.0), int(y0 + i), line, 0.4)
                    pt.blend(int(x1 - fw * 0.2 - i * 1.0), int(y0 + i), line, 0.4)
                pt.shade_band(R("bottom"), 0, 1, darker(skin, 0.6), 0.6)
            if tag == "neck":
                x0, y0, x1, y1 = R("front")
                fw = x1 - x0
                for sx in (0.25, 0.75):  # sternocleidomastoid
                    for i in range(int(y1 - y0)):
                        pt.blend(int(x0 + fw * sx + (i * (0.3 if sx < .5 else -0.3))), y0 + i, line, 0.35)
                pt.shade_band(R("back"), 0.0, 1.0, (180, 70, 65), 0.28)  # the nape
            if tag in ("fingers", "thumb"):
                for fname in ("front", "back", "bottom"):
                    x0, y0, x1, y1 = R(fname)
                    n = 4 if tag == "fingers" else 1
                    for i in range(1, n):
                        pt.vline(x0 + (x1 - x0) * i / n, y0, y1, darker(skin, 0.6), 0.75)
                    for k in (0.35, 0.7):
                        pt.hline(x0, x1, y0 + (y1 - y0) * k, darker(skin, 0.78), 0.4)
                x0, y0, x1, y1 = R("bottom")
                n = 4 if tag == "fingers" else 1
                for i in range(n):
                    pt.ellipse(x0 + (x1 - x0) * (i + .5) / n, y0 + (y1 - y0) * 0.25, (x1 - x0) / n * 0.32, (y1 - y0) * 0.18, (235, 200, 190), 0.8)  # nails
            if tag == "palm":
                pt.shade_band(R("front"), 0.0, 1.0, darker(skin, 0.85), 0.3, vertical=False)
                x0, y0, x1, y1 = R("side2")
                for i in range(1, 4):
                    pt.blend(x0 + 1, int(y0 + (y1 - y0) * i / 4), darker(skin, 0.7), 0.4)
            if tag in ("thigh", "upperarm", "forearm", "shin"):
                fr = R("front")
                pt.shade_band(fr, 0.0, 0.18, darker(skin, 0.82), 0.25, vertical=False)
                pt.shade_band(fr, 0.82, 1.0, darker(skin, 0.82), 0.25, vertical=False)
                if tag == "shin":
                    pt.shade_band(fr, 0.0, 0.12, darker(skin, 0.7), 0.35)  # knee cap
                    x0, y0, x1, y1 = fr
                    pt.ellipse((x0 + x1) / 2, y0 + 3, (x1 - x0) * 0.25, 3, hi, 0.4, soft=0.7)
                if tag == "forearm":
                    x0, y0, x1, y1 = R("back")
                    pt.ellipse((x0 + x1) / 2, y0 + 2, (x1 - x0) * 0.25, 2, darker(skin, 0.75), 0.5, soft=0.7)  # elbow
                if style.get("veins"):
                    for fname in ("front", "side1"):
                        x0, y0, x1, y1 = R(fname)
                        x = x0 + (x1 - x0) * pt.rng.uniform(0.3, 0.7)
                        for y in range(y0, y1):
                            x += pt.rng.uniform(-0.6, 0.6)
                            pt.blend(int(x), y, style["veins"], 0.35)
            if tag == "foot":
                x0, y0, x1, y1 = R("top")
                n = 5
                for i in range(1, n):
                    pt.vline(x0 + (x1 - x0) * i / n, y0, y0 + (y1 - y0) * 0.22, darker(skin, 0.6), 0.7)
                pt.hline(x0, x1, y0 + (y1 - y0) * 0.22, darker(skin, 0.8), 0.4)
            if tag == "deltoid":
                pt.shade_band(R("side1"), 0.7, 1.0, darker(skin, 0.7), 0.4)
                pt.shade_band(R("side2"), 0.7, 1.0, darker(skin, 0.7), 0.4)

    # ---------------- style overlays over the whole atlas (fibers, plates, steam burns)
    if style.get("fibers"):
        img = pt.img
        a = img[..., 3] > 0
        fib = (np.sin(np.arange(W)[None, :] * 1.7 + pt.n1 * 12) > 0.55)
        tint = np.array(style["fibers"], dtype=float)
        sel = a & fib
        img[sel, :3] = img[sel, :3] * 0.65 + tint * 0.35
        ten = (pt.n2 > 0.17) & a
        img[ten, :3] = img[ten, :3] * 0.4 + np.array((228, 212, 196)) * 0.6
    if style.get("fur"):
        img = pt.img
        a = img[..., 3] > 0
        fr = np.random.default_rng(seed + 3)
        for _ in range(int(W * H * 0.06)):
            x = fr.integers(0, W); y = fr.integers(0, H - 6)
            if not a[y, x]:
                continue
            for i in range(fr.integers(2, 6)):
                if a[y + i, x]:
                    k = 0.55 if fr.random() < 0.6 else 1.25
                    img[y + i, x, :3] = np.clip(np.array(style["fur"]) * k * 0.7 + img[y + i, x, :3] * 0.3, 0, 255)
    if style.get("plates"):
        img = pt.img
        a = img[..., 3] > 0
        yy, xx = np.mgrid[0:H, 0:W]
        cell = 12
        seam = ((xx % cell) < 1) | (((yy + (xx // cell) * 5) % cell) < 1)
        img[a & seam, :3] = np.array((70, 72, 80)) if not style.get("plate_tint") else np.array(style["plate_tint"]) * 0.55
        bev = ((xx % cell) == 1) | (((yy + (xx // cell) * 5) % cell) == 1)
        img[a & bev, :3] = np.clip(img[a & bev, :3] * 1.18, 0, 255)
        if style.get("cracked"):
            under = np.array((150, 40, 34), dtype=float)
            hole = (pt.n1 > 0.12) & a
            img[hole, :3] = under * (0.8 + 0.4 * (pt.n2[hole, None] + 0.5))
            rim = (pt.n1 > 0.09) & (pt.n1 <= 0.12) & a
            img[rim, :3] = np.array((45, 40, 40))
    pt.save(path)

STYLES = {
    "colossus_0": dict(skin=(226, 183, 156), hair=(78, 52, 34), iris=(92, 66, 40)),
    "colossus_1": dict(skin=(190, 133, 96), hair=(28, 24, 22), iris=(40, 30, 22), veins=(120, 70, 70)),
    "colossus_2": dict(skin=(218, 152, 130), hair=None, iris=(60, 80, 60), lip=(170, 95, 90), mottle=0.12),
    "colossus_3": dict(skin=(200, 178, 165), hair=(205, 176, 110), iris=(40, 90, 130)),
    "colossus_erratic": dict(skin=(236, 206, 190), hair=(36, 32, 30), iris=(14, 12, 12), eyes=1.45, lipless=True, gum=(185, 90, 95), mottle=0.14),
    "shifter": dict(skin=(150, 100, 72), hair=(20, 17, 16), iris=(255, 170, 40), sclera=(255, 228, 150), lipless=True, gum=(160, 70, 70), veins=(110, 60, 50)),
    "behemoth": dict(skin=(150, 44, 38), hair=(26, 20, 18), iris=(240, 236, 220), sclera=(250, 248, 238), lipless=True, gum=(120, 30, 30), fibers=(205, 80, 70), nobrows=True),
    "ironhide": dict(skin=(212, 208, 194), hair=None, iris=(235, 80, 40), sclera=(30, 28, 30), lipless=True, gum=(90, 90, 96), plates=True, nobrows=True),
    "shifter_bulwark": dict(skin=(196, 190, 176), hair=(230, 218, 170), iris=(70, 120, 200), sclera=(240, 236, 226), lipless=True, gum=(120, 110, 105), plates=True, plate_tint=(214, 200, 150), nobrows=True),
    "shifter_cinder": dict(skin=(120, 36, 30), hair=(14, 10, 10), iris=(255, 120, 40), sclera=(255, 220, 160), lipless=True, gum=(90, 20, 20), fibers=(230, 110, 60), nobrows=True),
    "shifter_hurler": dict(skin=(150, 118, 92), hair=(70, 54, 40), iris=(200, 160, 60), fur=(92, 70, 50), veins=(110, 70, 60)),
    "shifter_fang": dict(skin=(110, 92, 84), hair=(240, 236, 228), iris=(250, 240, 230), sclera=(20, 18, 18), lipless=True, gum=(150, 40, 50), eyes=0.8, mottle=0.14),
    "shifter_hardened": dict(skin=(214, 232, 244), hair=None, iris=(120, 200, 255), sclera=(230, 245, 255), lipless=True, gum=(170, 200, 220), plates=True, plate_tint=(150, 200, 235), nobrows=True),
    "ironhide_broken": dict(skin=(205, 200, 186), hair=None, iris=(235, 80, 40), sclera=(30, 28, 30), lipless=True, gum=(90, 90, 96), plates=True, cracked=True, nobrows=True),
}
os.makedirs(TEX, exist_ok=True)
for i, (name, st) in enumerate(STYLES.items()):
    paint(st, 100 + i * 13, f"{TEX}/{name}.png")
print(f"parts={len(P)} boxes={len(boxes)} -> {JAVA}")
