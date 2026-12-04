// Draws Palvera's default wallpapers: the sharp blossom in front of out-of-focus forget-me-nots
// in blue and bud pink, with film grain. Run through blossom_wallpaper.py, which sets LAYOUT_NAME.

// The blossom path's own bounds in the 108-unit icon grid.
const PATH_CENTRE_X = 54.9;
const PATH_CENTRE_Y = 55.13;
const PATH_WIDTH = 52.3;

const SHARP_COLOUR = '#E9EEF7';

// Buds: x, y, width, colour, rotation, blur radius, alpha; far buds small and crisp, near ones large and soft.
// The sharp blossom sits low on the left in both, away from the corner button at the bottom right.
const LAYOUTS = {
  portrait: {
    width: 1080,
    height: 2400,
    sharp: { x: 360, y: 1500, width: 620 },
    buds: [
      [880, 380, 640, '#e98cc0', 0.4, 60, 0.9],
      [150, 560, 340, '#5a8ff4', -0.6, 26, 0.9],
      [660, 930, 260, '#9cc0fa', 1.1, 14, 0.85],
      [1000, 1280, 900, '#3f78ee', 0.2, 90, 0.95],
      [60, 2200, 960, '#e98cc0', -0.2, 100, 0.85],
      [860, 2180, 440, '#9cc0fa', 0.9, 34, 0.9],
      [400, 170, 220, '#e98cc0', 2.1, 10, 0.8],
      [1010, 1830, 240, '#f0b0d2', 0.4, 12, 0.85],
    ],
  },
  landscape: {
    width: 2400,
    height: 1080,
    sharp: { x: 640, y: 580, width: 620 },
    buds: [
      [1880, 210, 700, '#e98cc0', 0.4, 60, 0.9],
      [180, 150, 320, '#5a8ff4', -0.6, 26, 0.9],
      [1240, 260, 260, '#9cc0fa', 1.1, 14, 0.85],
      [2330, 760, 900, '#3f78ee', 0.2, 90, 0.95],
      [1280, 1080, 900, '#e98cc0', -0.2, 100, 0.85],
      [1660, 700, 420, '#9cc0fa', 0.9, 34, 0.9],
      [900, 90, 220, '#e98cc0', 2.1, 10, 0.8],
      [60, 1000, 380, '#3f78ee', 0.7, 40, 0.85],
      [1020, 960, 200, '#f0b0d2', 0.4, 12, 0.85],
    ],
  },
};

const layout = LAYOUTS[window.LAYOUT_NAME || 'portrait'];
const blossomPath = new Path2D(document.getElementById('blossom').getAttribute('d'));

function seededRandom(seed) {
  return () => {
    seed |= 0;
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function drawBlossom(context, { x, y, width, colour, rotation = 0, blur = 0, alpha = 1 }) {
  const scale = width / PATH_WIDTH;
  context.save();
  context.globalAlpha = alpha;
  context.filter = blur ? `blur(${blur}px)` : 'none';
  context.translate(x, y);
  context.rotate(rotation);
  context.scale(scale, scale);
  context.translate(-PATH_CENTRE_X, -PATH_CENTRE_Y);
  context.fillStyle = colour;
  context.fill(blossomPath, 'evenodd');
  context.restore();
}

// A soft dark pool under the sharp blossom, so it reads over any bud behind it.
function darkenBehindSharp(context) {
  const { x, y } = layout.sharp;
  const pool = context.createRadialGradient(x, y, 0, x, y, 520);
  pool.addColorStop(0, 'rgba(12, 18, 40, 0.6)');
  pool.addColorStop(1, 'rgba(12, 18, 40, 0)');
  context.fillStyle = pool;
  context.fillRect(0, 0, layout.width, layout.height);
}

function addGrain(context, strength, seed) {
  const random = seededRandom(seed);
  const image = context.getImageData(0, 0, layout.width, layout.height);
  const pixels = image.data;
  for (let i = 0; i < pixels.length; i += 4) {
    const shift = (random() - 0.5) * strength * 255;
    pixels[i] += shift;
    pixels[i + 1] += shift;
    pixels[i + 2] += shift;
  }
  context.putImageData(image, 0, 0);
}

const context = document.getElementById('wallpaper').getContext('2d');
context.fillStyle = '#0e1630';
context.fillRect(0, 0, layout.width, layout.height);
for (const [x, y, width, colour, rotation, blur, alpha] of layout.buds) {
  drawBlossom(context, { x, y, width, colour, rotation, blur, alpha });
}
darkenBehindSharp(context);
addGrain(context, 0.09, 11);
drawBlossom(context, { ...layout.sharp, colour: SHARP_COLOUR });
