(function () {
  const canvas = document.getElementById("simCanvas");
  if (!canvas) return;
  const ctx = canvas.getContext("2d");
  const tabs = document.querySelectorAll(".sim-tab, .hu-rail .dot");
  let mode = "map";
  let t = 0;

  function setMode(next) {
    mode = next;
    tabs.forEach((el) => {
      el.classList.toggle("active", el.dataset.mode === next && el.classList.contains("sim-tab"));
      el.classList.toggle("on", el.dataset.mode === next && el.classList.contains("dot"));
    });
  }

  tabs.forEach((el) => {
    el.addEventListener("click", () => {
      if (el.dataset.mode) setMode(el.dataset.mode);
    });
  });

  function roundRect(x, y, w, h, r) {
    ctx.beginPath();
    ctx.roundRect(x, y, w, h, r);
  }

  function drawMap(w, h) {
    ctx.fillStyle = "#0F141E";
    ctx.fillRect(0, 0, w, h);

    // Scrolling map grid & blocks
    const offset = (t * 40) % 70;
    ctx.strokeStyle = "rgba(255,255,255,0.06)";
    ctx.lineWidth = 1.5;
    for (let x = 0; x < w; x += 70) {
      ctx.beginPath();
      ctx.moveTo(x, 0);
      ctx.lineTo(x, h);
      ctx.stroke();
    }
    for (let y = offset; y < h; y += 70) {
      ctx.beginPath();
      ctx.moveTo(0, y);
      ctx.lineTo(w, y);
      ctx.stroke();
    }

    // Active route polyline
    ctx.strokeStyle = "#1E3A8A";
    ctx.lineWidth = 16;
    ctx.lineCap = "round";
    ctx.beginPath();
    ctx.moveTo(w * 0.5, h);
    ctx.lineTo(w * 0.5, h * 0.45);
    ctx.lineTo(w * 0.72, h * 0.24);
    ctx.stroke();

    ctx.strokeStyle = "#38BDF8";
    ctx.lineWidth = 9;
    ctx.stroke();

    // Ego chevron
    const cx = w * 0.5;
    const cy = h * 0.65;
    ctx.fillStyle = "#2563EB";
    ctx.strokeStyle = "#FFFFFF";
    ctx.lineWidth = 3;
    ctx.beginPath();
    ctx.moveTo(cx, cy - 18);
    ctx.lineTo(cx + 14, cy + 14);
    ctx.lineTo(cx, cy + 6);
    ctx.lineTo(cx - 14, cy + 14);
    ctx.closePath();
    ctx.fill();
    ctx.stroke();

    // Turn card top-left
    ctx.fillStyle = "rgba(16,185,129,0.92)";
    roundRect(16, 16, 250, 62, 14);
    ctx.fill();
    ctx.fillStyle = "#FFFFFF";
    ctx.font = "bold 18px system-ui";
    ctx.fillText("240 m · Turn right", 32, 42);
    ctx.font = "13px system-ui";
    ctx.fillText("onto King Abdullah Rd", 32, 64);

    // Speed + Speed Limit bottom-left
    ctx.fillStyle = "rgba(17,20,27,0.9)";
    roundRect(16, h - 64, 112, 48, 12);
    ctx.fill();
    ctx.fillStyle = "#FFFFFF";
    ctx.font = "bold 22px system-ui";
    ctx.fillText("74", 30, h - 32);
    ctx.fillStyle = "#94A3B8";
    ctx.font = "12px system-ui";
    ctx.fillText("km/h", 64, h - 33);

    ctx.fillStyle = "#FFFFFF";
    ctx.beginPath();
    ctx.arc(162, h - 40, 22, 0, Math.PI * 2);
    ctx.fill();
    ctx.strokeStyle = "#EF4444";
    ctx.lineWidth = 4;
    ctx.stroke();
    ctx.fillStyle = "#111827";
    ctx.font = "bold 15px system-ui";
    ctx.textAlign = "center";
    ctx.fillText("80", 162, h - 35);
    ctx.textAlign = "left";
  }

  function drawGauge(cx, cy, r, frac, val, lbl, color) {
    ctx.strokeStyle = "rgba(255,255,255,0.12)";
    ctx.lineWidth = 12;
    ctx.lineCap = "round";
    ctx.beginPath();
    ctx.arc(cx, cy, r, Math.PI * 0.75, Math.PI * 2.25);
    ctx.stroke();

    ctx.strokeStyle = color;
    ctx.beginPath();
    ctx.arc(cx, cy, r, Math.PI * 0.75, Math.PI * 0.75 + Math.PI * 1.5 * frac);
    ctx.stroke();

    ctx.fillStyle = "#FFFFFF";
    ctx.font = "bold 26px system-ui";
    ctx.textAlign = "center";
    ctx.fillText(val, cx, cy + 6);
    ctx.fillStyle = "#94A3B8";
    ctx.font = "12px system-ui";
    ctx.fillText(lbl, cx, cy + 28);
    ctx.textAlign = "left";
  }

  function drawObd(w, h) {
    ctx.fillStyle = "#090B10";
    ctx.fillRect(0, 0, w, h);
    const rpm = Math.round(2400 + Math.sin(t * 1.8) * 650);
    const load = Math.round(42 + Math.cos(t * 1.3) * 14);
    const spd = Math.round(74 + Math.sin(t * 1.8) * 8);

    drawGauge(w * 0.24, h * 0.54, 78, rpm / 7000, String(rpm), "RPM", "#FE3211");
    drawGauge(w * 0.76, h * 0.54, 78, load / 100, load + "%", "ENGINE LOAD", "#10B981");

    ctx.textAlign = "center";
    ctx.fillStyle = "#FFFFFF";
    ctx.font = "bold 54px system-ui";
    ctx.fillText(String(spd), w * 0.5, h * 0.50);
    ctx.fillStyle = "#94A3B8";
    ctx.font = "14px system-ui";
    ctx.fillText("KM/H", w * 0.5, h * 0.59);
    ctx.fillStyle = "#38BDF8";
    ctx.font = "bold 16px system-ui";
    ctx.fillText("89°C  ·  14.1V", w * 0.5, h * 0.72);
    ctx.fillStyle = "#CBD5E1";
    ctx.font = "bold 13px system-ui";
    ctx.fillText("OBD-II: Connected · All systems nominal", w * 0.5, 32);
    ctx.textAlign = "left";
  }

  function drawAdas(w, h) {
    const vpY = h * 0.36;
    const sky = ctx.createLinearGradient(0, 0, 0, vpY);
    sky.addColorStop(0, "#06080E");
    sky.addColorStop(1, "#162238");
    ctx.fillStyle = sky;
    ctx.fillRect(0, 0, w, vpY);

    ctx.fillStyle = "#0D1119";
    ctx.fillRect(0, vpY, w, h - vpY);

    // Perspective road
    ctx.fillStyle = "#1E2533";
    ctx.beginPath();
    ctx.moveTo(w * 0.44, vpY);
    ctx.lineTo(w * 0.56, vpY);
    ctx.lineTo(w * 0.88, h);
    ctx.lineTo(w * 0.12, h);
    ctx.closePath();
    ctx.fill();

    // Ego lane corridor
    ctx.fillStyle = "rgba(56,189,248,0.14)";
    ctx.beginPath();
    ctx.moveTo(w * 0.47, vpY);
    ctx.lineTo(w * 0.53, vpY);
    ctx.lineTo(w * 0.66, h);
    ctx.lineTo(w * 0.34, h);
    ctx.closePath();
    ctx.fill();

    // Lead car box
    const dist = 18 + Math.sin(t * 1.4) * 5;
    const carY = vpY + 48;
    ctx.fillStyle = "#334155";
    roundRect(w * 0.5 - 32, carY, 64, 34, 8);
    ctx.fill();
    ctx.fillStyle = "#EF4444";
    ctx.fillRect(w * 0.5 - 26, carY + 20, 14, 5);
    ctx.fillRect(w * 0.5 + 12, carY + 20, 14, 5);

    // TTC pill
    ctx.fillStyle = "rgba(18,20,26,0.85)";
    roundRect(w - 190, 16, 174, 32, 16);
    ctx.fill();
    ctx.fillStyle = "#10B981";
    ctx.beginPath();
    ctx.arc(w - 172, 32, 5, 0, Math.PI * 2);
    ctx.fill();
    ctx.fillStyle = "#F2F3F5";
    ctx.font = "bold 13px system-ui";
    ctx.fillText(dist.toFixed(1) + " m · TTC 2.6 s", w - 158, 37);

    // Ego car
    ctx.fillStyle = "#283142";
    roundRect(w * 0.5 - 46, h - 54, 92, 40, 12);
    ctx.fill();
    ctx.fillStyle = "#FE3211";
    ctx.fillRect(w * 0.5 - 36, h - 24, 18, 6);
    ctx.fillRect(w * 0.5 + 18, h - 24, 18, 6);
  }

  function frame() {
    t += 0.03;
    const w = canvas.width;
    const h = canvas.height;
    if (mode === "map") drawMap(w, h);
    else if (mode === "obd") drawObd(w, h);
    else drawAdas(w, h);
    requestAnimationFrame(frame);
  }
  frame();

  const clk = document.getElementById("clockLbl");
  if (clk) {
    const updateClk = () => {
      const d = new Date();
      clk.textContent =
        String(d.getHours()).padStart(2, "0") + ":" + String(d.getMinutes()).padStart(2, "0");
    };
    updateClk();
    setInterval(updateClk, 15000);
  }
})();
