"""
DOZAI Agent — Python Visualization Microservice
================================================
Flask API that renders charts / diagrams to base64 PNG.

Routes:
  GET  /health         → service status
  GET  /types          → list of supported viz types
  POST /render         → render single chart  { vizType, title, data, ... }
  POST /render/batch   → render multiple      { charts: [...], format, dpi }
"""

import io
import time
import base64
import logging
import argparse

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt

from flask import Flask, request, jsonify
from flask_cors import CORS

from renderers.charts import RENDERER_MAP

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s  %(levelname)-8s  %(message)s"
)
log = logging.getLogger("dozai.viz")

app = Flask(__name__)
CORS(app, resources={r"/*": {"origins": "*"}})

log.info(f"Loaded {len(RENDERER_MAP)} chart types: {sorted(RENDERER_MAP.keys())}")


# ─── Helpers ──────────────────────────────────────────────────────────────────

def _norm(s: str) -> str:
    return s.lower().replace("-", "_").replace(" ", "_").strip()


def _resolve(viz_type: str):
    if viz_type in RENDERER_MAP:
        return viz_type, RENDERER_MAP[viz_type]
    # Fuzzy match
    for k in RENDERER_MAP:
        if viz_type in k or k in viz_type:
            return k, RENDERER_MAP[k]
    raise KeyError(viz_type)


def _encode(fig, fmt: str, dpi: int) -> tuple[str, str]:
    buf = io.BytesIO()
    if fmt == "svg":
        fig.savefig(buf, format="svg", bbox_inches="tight")
        mime = "image/svg+xml"
    else:
        fig.savefig(buf, format="png", dpi=dpi, bbox_inches="tight")
        mime = "image/png"
    plt.close(fig)
    buf.seek(0)
    return base64.b64encode(buf.read()).decode(), mime


# ─── Routes ───────────────────────────────────────────────────────────────────

@app.route("/health")
def health():
    return jsonify({"status": "ok", "service": "DOZAI Viz", "charts": len(RENDERER_MAP)})


@app.route("/types")
def types():
    return jsonify({"types": sorted(RENDERER_MAP.keys())})


@app.route("/render", methods=["POST"])
def render():
    t0 = time.perf_counter()
    payload = request.get_json(force=True, silent=True)
    if not payload:
        return jsonify({"success": False, "error": "Empty body"}), 400

    viz_type = _norm(payload.get("vizType", "bar"))
    fmt      = payload.get("format", "png").lower()
    dpi      = int(payload.get("dpi", 150))
    w        = int(payload.get("width",  1200)) / 100
    h        = int(payload.get("height", 700))  / 100

    try:
        resolved, renderer = _resolve(viz_type)
        log.info(f"Render: {resolved}")
        fig = renderer(payload, w, h)
        img, mime = _encode(fig, fmt, dpi)
        return jsonify({
            "success": True,
            "vizType": resolved,
            "format":  fmt,
            "image":   img,
            "mimeType": mime,
            "renderMs": round((time.perf_counter() - t0) * 1000),
        })
    except KeyError:
        return jsonify({"success": False, "error": f"Unknown vizType: '{viz_type}'"}), 400
    except Exception as e:
        log.error(f"Render error: {e}", exc_info=True)
        return jsonify({"success": False, "error": str(e)}), 500


@app.route("/render/batch", methods=["POST"])
def render_batch():
    body   = request.get_json(force=True, silent=True) or {}
    charts = body.get("charts", [])
    fmt    = body.get("format", "png").lower()
    dpi    = int(body.get("dpi", 150))
    w      = int(body.get("width",  1200)) / 100
    h      = int(body.get("height", 700))  / 100

    results = []
    for idx, chart in enumerate(charts):
        try:
            viz_type = _norm(chart.get("vizType", "bar"))
            _, renderer = _resolve(viz_type)
            fig = renderer(chart, w, h)
            img, mime = _encode(fig, fmt, dpi)
            results.append({"chartIndex": idx, "success": True, "image": img, "mimeType": mime})
        except Exception as e:
            results.append({"chartIndex": idx, "success": False, "error": str(e)})

    return jsonify({"success": True, "results": results})


# ─── Entry point ──────────────────────────────────────────────────────────────

if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--port",  type=int, default=5050)
    parser.add_argument("--host",  default="0.0.0.0")
    parser.add_argument("--debug", action="store_true")
    args = parser.parse_args()

    print("=" * 50)
    print("  DOZAI Agent — Viz Microservice")
    print(f"  {len(RENDERER_MAP)} chart types registered")
    print(f"  http://{args.host}:{args.port}")
    print("=" * 50)

    app.run(host=args.host, port=args.port, debug=args.debug, threaded=True)
