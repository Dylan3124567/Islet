#plain bodies of clothes to build armor on, m is the material
from forms import *


def chest(m=0, wide=9.4, tall=12.5, shoulder=2.9, out=5.2, neck=2.4, waist=0.85):
    #the neck is open like on the real ones, waist under 1 pulls the belly in
    body = box(wide, tall, 5, m, 2).at(0, -0.8)
    slim = Form(lambda p: body.f(np.stack([p[..., 0] / np.where(p[..., 1] < 1, np.clip(1 - (1 - waist) * (1 - p[..., 1]) / 5, waist, 1), 1), p[..., 1], p[..., 2]], -1)))
    arms = ball(shoulder, m).size(1.15, 0.95, 1).at(out, 3.6).both()
    return slim.melt(arms, 0.8) - drum(neck, 30).size(1, 1, 1.35).turn(x=90).at(0, 6.4)


def sleeves(m=0, long=6, r=1.7, out=5.9, cuff=None):
    arm = rod((out - 0.4, 4, 0), (out + 0.5, 4 - long, 0.4), r, m, r * 0.95)
    if cuff is not None:
        arm = arm + drum(r + 0.35, 1.5, cuff).at(out + 0.5, 4 - long, 0.4)
    return arm.both()


def skirt(m=0, top=3.8, bottom=6.4, long=9, folds=7):
    def f(p):
        turn = np.arctan2(p[..., 0], p[..., 2])
        low = np.clip(0.5 - p[..., 1] / long, 0, 1)
        r = top + (bottom - top) * low + 0.45 * low * np.cos(turn * folds * 2)
        return flat(np.hypot(p[..., 0], p[..., 2] * 1.5) - r, np.abs(p[..., 1]) - long / 2) * 0.6, np.full(p.shape[:-1], m)
    return Form(f)


def legs(m=0, thigh=2.7, ankle=2.15, long=9.5, apart=3.3, hips=11):
    #wide at the hips, the legs get thinner towards the feet
    return (box(hips, 4.2, 5, m, 1.2).at(0, 4.6).melt(drum(ankle, long, m, thigh).at(apart, -2.2).both(), 0.8)) - box(1.9, 9, 30, 0, 0.6).at(0, -3.6)


def boots(m=0, high=6.5, ankle=2.0, top=2.4, toe=2.4, apart=3.9, sole=1):
    #the toes point a bit outwards, sole is a material or None
    foot = ball(toe, m).size(1.3, 0.85, 1.35).at(apart + 1.1, -4, 1.1)
    out = drum(ankle, high, m, top).at(apart, high / 2 - 4.5).melt(foot, 1.2) - ball(top * 0.75, INSIDE).at(apart, high - 3.8, 1)
    if sole is not None:
        out = out + box(6, 1.1, 6, sole, 0.4).at(apart + 0.8, -6, 0.8)
    return out.both()


def hat(m=0, r=6.2, long=5, face=(6.4, 5), nose=False):
    #a dome with a dark opening for the face
    out = (ball(r, m) & box(30, 20, 30).at(0, 10)) + drum(r - 0.1, long, m).at(0, -long / 2)
    w, h = face
    out = out - box(w, h, 8, INSIDE, 0.5).at(0, h / 2 - long + 0.2, 5.5) - box(w + 0.6, 4, 30, INSIDE).at(0, -long - 1)
    if nose:
        out = out + box(1.3, h * 0.8, 1, m, 0.3).at(0, h * 0.6 - long + 0.8, r - 0.6)
    return out.at(0, 0.4)
