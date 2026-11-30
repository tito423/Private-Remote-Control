// Self-contained zero-dependency QR Code SVG generator (ISO/IEC 18004, Byte mode, ECC Level L, Versions 1-8)
(function () {
  const GF_EXP = new Uint8Array(512);
  const GF_LOG = new Uint8Array(256);
  let x = 1;
  for (let i = 0; i < 255; i++) {
    GF_EXP[i] = x;
    GF_LOG[x] = i;
    x <<= 1;
    if (x & 0x100) x ^= 0x11d;
  }
  for (let i = 255; i < 512; i++) GF_EXP[i] = GF_EXP[i - 255];

  function gfMul(a, b) { return a === 0 || b === 0 ? 0 : GF_EXP[GF_LOG[a] + GF_LOG[b]]; }

  function rsGenerator(degree) {
    let poly = [1];
    for (let i = 0; i < degree; i++) {
      const next = new Array(poly.length + 1).fill(0);
      const root = GF_EXP[i];
      for (let j = 0; j < poly.length; j++) {
        next[j] ^= poly[j];
        next[j + 1] ^= gfMul(poly[j], root);
      }
      poly = next;
    }
    return poly;
  }

  function rsRemainder(data, ecLen) {
    const gen = rsGenerator(ecLen);
    const res = new Uint8Array(ecLen);
    for (let i = 0; i < data.length; i++) {
      const factor = data[i] ^ res[0];
      res.copyWithin(0, 1);
      res[ecLen - 1] = 0;
      for (let j = 0; j < ecLen; j++) res[j] ^= gfMul(gen[j + 1], factor);
    }
    return res;
  }

  // [version, size, totalDataCodewords, ecPerBlock, blocks, alignPositions]
  const VERSIONS = [
    [1, 21, 19, 7, 1, []],
    [2, 25, 34, 10, 1, [6, 18]],
    [3, 29, 55, 15, 1, [6, 22]],
    [4, 33, 80, 20, 1, [6, 26]],
    [5, 37, 108, 26, 1, [6, 30]],
    [6, 41, 136, 18, 2, [6, 34]],
    [7, 45, 156, 20, 2, [6, 22, 38]],
    [8, 49, 194, 24, 2, [6, 24, 42]],
  ];

  function encodeQr(text) {
    const bytes = new TextEncoder().encode(String(text));
    const vInfo = VERSIONS.find((v) => bytes.length + 2 <= v[2]) || VERSIONS[VERSIONS.length - 1];
    const [ver, size, dataCap, ecLen, numBlocks, align] = vInfo;
    const payload = bytes.slice(0, Math.max(0, dataCap - 2));

    const bits = [];
    const pushBits = (val, len) => { for (let i = len - 1; i >= 0; i--) bits.push((val >> i) & 1); };
    pushBits(0b0100, 4); // Byte mode
    pushBits(payload.length, 8);
    for (const b of payload) pushBits(b, 8);
    pushBits(0, Math.min(4, dataCap * 8 - bits.length));
    while (bits.length % 8 !== 0) bits.push(0);
    const dataCw = [];
    for (let i = 0; i < bits.length; i += 8) {
      let byte = 0;
      for (let j = 0; j < 8; j++) byte = (byte << 1) | bits[i + j];
      dataCw.push(byte);
    }
    const pads = [0xec, 0x11];
    for (let i = 0; dataCw.length < dataCap; i++) dataCw.push(pads[i % 2]);

    const blockSize = Math.floor(dataCap / numBlocks);
    const dataBlocks = [];
    const ecBlocks = [];
    for (let b = 0; b < numBlocks; b++) {
      const slice = dataCw.slice(b * blockSize, (b + 1) * blockSize);
      dataBlocks.push(slice);
      ecBlocks.push(rsRemainder(slice, ecLen));
    }
    const finalCw = [];
    for (let i = 0; i < blockSize; i++) for (let b = 0; b < numBlocks; b++) finalCw.push(dataBlocks[b][i]);
    for (let i = 0; i < ecLen; i++) for (let b = 0; b < numBlocks; b++) finalCw.push(ecBlocks[b][i]);

    const grid = Array.from({ length: size }, () => new Int8Array(size).fill(-1));
    const isFunc = Array.from({ length: size }, () => new Uint8Array(size));

    const setFunc = (r, c, v) => {
      if (r >= 0 && r < size && c >= 0 && c < size) { grid[r][c] = v ? 1 : 0; isFunc[r][c] = 1; }
    };
    const drawFinder = (r0, c0) => {
      for (let r = -1; r <= 7; r++) for (let c = -1; c <= 7; c++) {
        const inside = r >= 0 && r <= 6 && c >= 0 && c <= 6;
        const on = inside && (r === 0 || r === 6 || c === 0 || c === 6 || (r >= 2 && r <= 4 && c >= 2 && c <= 4));
        setFunc(r0 + r, c0 + c, on);
      }
    };
    drawFinder(0, 0);
    drawFinder(0, size - 7);
    drawFinder(size - 7, 0);

    for (let i = 8; i < size - 8; i++) { setFunc(6, i, i % 2 === 0); setFunc(i, 6, i % 2 === 0); }
    for (const r of align) for (const c of align) {
      if (isFunc[r][c]) continue;
      for (let dr = -2; dr <= 2; dr++) for (let dc = -2; dc <= 2; dc++) {
        setFunc(r + dr, c + dc, Math.max(Math.abs(dr), Math.abs(dc)) !== 1);
      }
    }
    setFunc(size - 8, 8, 1);

    // Reserve format areas
    for (let i = 0; i < 9; i++) { if (i !== 6) { isFunc[8][i] = 1; isFunc[i][8] = 1; } }
    for (let i = 0; i < 8; i++) { isFunc[8][size - 1 - i] = 1; isFunc[size - 1 - i][8] = 1; }
    if (ver >= 7) {
      for (let i = 0; i < 6; i++) for (let j = 0; j < 3; j++) {
        isFunc[i][size - 11 + j] = 1;
        isFunc[size - 11 + j][i] = 1;
      }
    }

    // Place data bits with mask 0 ((r + c) % 2 === 0)
    let bitIdx = 0;
    const totalBits = finalCw.length * 8;
    for (let col = size - 1; col >= 1; col -= 2) {
      if (col === 6) col = 5;
      const upward = ((col + 1) & 2) === 0;
      for (let step = 0; step < size; step++) {
        const r = upward ? size - 1 - step : step;
        for (let dx = 0; dx < 2; dx++) {
          const c = col - dx;
          if (isFunc[r][c]) continue;
          const bit = bitIdx < totalBits ? (finalCw[bitIdx >> 3] >> (7 - (bitIdx & 7))) & 1 : 0;
          bitIdx++;
          grid[r][c] = bit ^ (((r + c) % 2 === 0) ? 1 : 0);
        }
      }
    }

    // Format bits for ECC L (01) + Mask 0 (000) -> 01000 -> BCH = 0x77c4
    const fmt = 0x77c4;
    const fmtBit = (k) => (fmt >> k) & 1;
    for (let i = 0; i < 6; i++) grid[8][i] = fmtBit(14 - i);
    grid[8][7] = fmtBit(8); grid[8][8] = fmtBit(7); grid[7][8] = fmtBit(6);
    for (let i = 0; i < 6; i++) grid[5 - i][8] = fmtBit(5 - i);
    for (let i = 0; i < 8; i++) grid[8][size - 8 + i] = fmtBit(7 - i);
    for (let i = 0; i < 7; i++) grid[size - 1 - i][8] = fmtBit(14 - i);

    if (ver >= 7) {
      const vBits = ver === 7 ? 0x07c94 : 0x085bc;
      for (let i = 0; i < 18; i++) {
        const b = (vBits >> i) & 1;
        grid[Math.floor(i / 3)][size - 11 + (i % 3)] = b;
        grid[size - 11 + (i % 3)][Math.floor(i / 3)] = b;
      }
    }

    const quiet = 2;
    const dim = size + quiet * 2;
    let d = '';
    for (let r = 0; r < size; r++) {
      for (let c = 0; c < size; c++) {
        if (grid[r][c] === 1) d += `M${c + quiet},${r + quiet}h1v1h-1z`;
      }
    }
    return `<svg viewBox="0 0 ${dim} ${dim}" xmlns="http://www.w3.org/2000/svg" shape-rendering="crispEdges"><rect width="${dim}" height="${dim}" fill="#ffffff"/><path d="${d}" fill="#101612"/></svg>`;
  }

  window.renderQrSvg = encodeQr;
})();
