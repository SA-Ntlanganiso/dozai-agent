"""
renderers/charts.py
────────────────────
Core chart renderers for DOZAI Agent viz microservice.
Supports: bar, line, pie, scatter, area, histogram, heatmap, funnel,
          flowchart, timeline, network_graph, mind_map
"""

import io
import math
import random
import textwrap
import numpy  as np
import matplotlib
import matplotlib.pyplot    as plt
import matplotlib.patches   as mpatches
import matplotlib.patheffects as pe
from matplotlib.gridspec    import GridSpec

matplotlib.use("Agg")

# ─── Palette ──────────────────────────────────────────────────────────────────
PALETTE   = ["#1B4ED8", "#0EA5E9", "#7C3AED", "#059669", "#DC2626",
             "#D97706", "#DB2777", "#0891B2", "#65A30D", "#9333EA"]
BG        = "#FAFAF9"
GRID_CLR  = "#E5E4E2"
TEXT_DARK = "#111111"
TEXT_MID  = "#5A5A5A"


def _base_fig(w, h, title=None):
    fig, ax = plt.subplots(figsize=(w, h))
    fig.patch.set_facecolor(BG)
    ax.set_facecolor(BG)
    ax.spines[["top", "right"]].set_visible(False)
    ax.spines[["left", "bottom"]].set_color(GRID_CLR)
    ax.tick_params(colors=TEXT_MID, labelsize=9)
    ax.grid(axis="y", color=GRID_CLR, linewidth=0.8, linestyle="--", alpha=0.7)
    if title:
        ax.set_title(title, fontsize=13, fontweight="bold", color=TEXT_DARK,
                     pad=14, loc="left")
    return fig, ax


def _extract(data, x_key="label", y_key="value"):
    """Extract labels + values from list of dicts, falling back gracefully."""
    if not data:
        data = [{"label": f"Item {i}", "value": random.randint(20, 90)} for i in range(5)]
    labels = [str(d.get(x_key) or d.get("x") or d.get("name") or f"Item {i}")
              for i, d in enumerate(data)]
    values = [float(d.get(y_key) or d.get("y") or d.get("count") or 0)
              for d in data]
    return labels, values


# ── Bar ───────────────────────────────────────────────────────────────────────
def bar_chart(payload, w, h):
    data   = payload.get("data", [])
    title  = payload.get("title", "Bar Chart")
    labels, values = _extract(data)

    fig, ax = _base_fig(w, h, title)
    colors  = [PALETTE[i % len(PALETTE)] for i in range(len(labels))]
    bars    = ax.bar(labels, values, color=colors, width=0.6,
                     zorder=3, edgecolor="white", linewidth=0.8)

    for bar, val in zip(bars, values):
        ax.text(bar.get_x() + bar.get_width() / 2, bar.get_height() + max(values) * 0.015,
                f"{val:,.0f}", ha="center", va="bottom", fontsize=9,
                fontweight="600", color=TEXT_DARK)

    ax.set_xticks(range(len(labels)))
    ax.set_xticklabels(labels, rotation=20 if len(labels) > 6 else 0, ha="right")
    fig.tight_layout()
    return fig


# ── Line ──────────────────────────────────────────────────────────────────────
def line_chart(payload, w, h):
    data   = payload.get("data", [])
    title  = payload.get("title", "Line Chart")
    labels, values = _extract(data)

    fig, ax = _base_fig(w, h, title)
    x = range(len(labels))
    ax.plot(x, values, color=PALETTE[0], linewidth=2.5, zorder=3, marker="o",
            markersize=6, markerfacecolor="white", markeredgecolor=PALETTE[0],
            markeredgewidth=2)
    ax.fill_between(x, values, alpha=0.12, color=PALETTE[0])
    ax.set_xticks(x)
    ax.set_xticklabels(labels, rotation=20 if len(labels) > 6 else 0, ha="right")
    fig.tight_layout()
    return fig


# ── Pie / Donut ───────────────────────────────────────────────────────────────
def pie_chart(payload, w, h):
    data   = payload.get("data", [])
    title  = payload.get("title", "Pie Chart")
    donut  = payload.get("donut", False)
    labels, values = _extract(data)

    fig, ax = plt.subplots(figsize=(w, h))
    fig.patch.set_facecolor(BG)
    ax.set_facecolor(BG)

    wedgeprops = dict(width=0.55, edgecolor="white", linewidth=2) if donut else \
                 dict(edgecolor="white", linewidth=2)
    wedges, texts, autotexts = ax.pie(
        values, labels=labels, colors=PALETTE[:len(values)],
        autopct="%1.1f%%", startangle=140,
        wedgeprops=wedgeprops, pctdistance=0.75 if donut else 0.6)

    for t in texts:    t.set_fontsize(9);  t.set_color(TEXT_MID)
    for t in autotexts: t.set_fontsize(9); t.set_fontweight("600"); t.set_color(TEXT_DARK)
    ax.set_title(title, fontsize=13, fontweight="bold", color=TEXT_DARK, pad=14, loc="left")
    fig.tight_layout()
    return fig


# ── Scatter ───────────────────────────────────────────────────────────────────
def scatter_plot(payload, w, h):
    data  = payload.get("data", [])
    title = payload.get("title", "Scatter Plot")

    xs = [float(d.get("x") or random.uniform(0, 100)) for d in data] or \
         [random.uniform(0, 100) for _ in range(30)]
    ys = [float(d.get("y") or random.uniform(0, 100)) for d in data] or \
         [random.uniform(0, 100) for _ in range(30)]

    fig, ax = _base_fig(w, h, title)
    ax.scatter(xs, ys, color=PALETTE[0], alpha=0.75, s=60,
               edgecolors="white", linewidth=0.8, zorder=3)
    fig.tight_layout()
    return fig


# ── Histogram ─────────────────────────────────────────────────────────────────
def histogram(payload, w, h):
    data   = payload.get("data", [])
    title  = payload.get("title", "Histogram")
    bins   = int(payload.get("bins", 15))
    _, values = _extract(data)
    if not values:
        values = np.random.normal(50, 15, 200).tolist()

    fig, ax = _base_fig(w, h, title)
    ax.hist(values, bins=bins, color=PALETTE[0], alpha=0.85,
            edgecolor="white", linewidth=0.8, zorder=3)
    fig.tight_layout()
    return fig


# ── Heatmap ───────────────────────────────────────────────────────────────────
def heatmap(payload, w, h):
    title  = payload.get("title", "Heatmap")
    matrix = payload.get("matrix")
    row_labels = payload.get("rowLabels", [])
    col_labels = payload.get("colLabels", [])

    if matrix is None:
        n = 6
        matrix = np.random.rand(n, n)
        row_labels = [f"R{i+1}" for i in range(n)]
        col_labels = [f"C{i+1}" for i in range(n)]
    else:
        matrix = np.array(matrix)

    fig, ax = plt.subplots(figsize=(w, h))
    fig.patch.set_facecolor(BG)
    ax.set_facecolor(BG)
    im = ax.imshow(matrix, cmap="Blues", aspect="auto")
    ax.set_xticks(range(len(col_labels))); ax.set_xticklabels(col_labels, fontsize=9)
    ax.set_yticks(range(len(row_labels))); ax.set_yticklabels(row_labels, fontsize=9)
    ax.set_title(title, fontsize=13, fontweight="bold", color=TEXT_DARK, pad=14)
    fig.colorbar(im, ax=ax, shrink=0.8)
    fig.tight_layout()
    return fig


# ── Area ──────────────────────────────────────────────────────────────────────
def area_chart(payload, w, h):
    data   = payload.get("data", [])
    title  = payload.get("title", "Area Chart")
    labels, values = _extract(data)

    fig, ax = _base_fig(w, h, title)
    x = range(len(labels))
    ax.fill_between(x, values, alpha=0.25, color=PALETTE[0])
    ax.plot(x, values, color=PALETTE[0], linewidth=2.5, zorder=3)
    ax.set_xticks(x)
    ax.set_xticklabels(labels, rotation=20 if len(labels) > 6 else 0, ha="right")
    fig.tight_layout()
    return fig


# ── Funnel ────────────────────────────────────────────────────────────────────
def funnel_chart(payload, w, h):
    data   = payload.get("data", [])
    title  = payload.get("title", "Funnel Chart")
    labels, values = _extract(data)
    if not values:
        labels, values = ["Awareness","Interest","Consideration","Intent","Purchase"], \
                         [1000, 600, 300, 150, 80]

    fig, ax = plt.subplots(figsize=(w, h))
    fig.patch.set_facecolor(BG); ax.set_facecolor(BG)
    ax.set_aspect("equal"); ax.axis("off")
    ax.set_title(title, fontsize=13, fontweight="bold", color=TEXT_DARK, pad=14)

    max_v = max(values)
    for i, (lbl, val) in enumerate(zip(labels, values)):
        ratio = val / max_v
        y  = len(values) - i - 1
        ax.barh(y, ratio, height=0.7, color=PALETTE[i % len(PALETTE)], left=(1 - ratio) / 2,
                edgecolor="white", linewidth=1.5)
        ax.text(0.5, y, f"{lbl}  ({val:,})", ha="center", va="center",
                fontsize=10, fontweight="600", color="white")
    fig.tight_layout()
    return fig


# ── Flowchart ─────────────────────────────────────────────────────────────────
def flowchart(payload, w, h):
    import networkx as nx

    title  = payload.get("title", "Flowchart")
    nodes  = payload.get("nodes")  or ["Start", "Process A", "Decision", "Process B", "End"]
    edges  = payload.get("edges")  or [[0,1],[1,2],[2,3],[2,4],[3,4]]

    G = nx.DiGraph()
    for n in nodes: G.add_node(n)
    for e in edges:
        if len(e) >= 2: G.add_edge(nodes[e[0]], nodes[e[1]])

    fig, ax = plt.subplots(figsize=(w, h))
    fig.patch.set_facecolor(BG); ax.set_facecolor(BG); ax.axis("off")
    ax.set_title(title, fontsize=13, fontweight="bold", color=TEXT_DARK, pad=14)

    pos = nx.spring_layout(G, seed=42, k=2)
    nx.draw_networkx_nodes(G, pos, ax=ax, node_color=PALETTE[0],
                           node_size=2500, alpha=0.9)
    nx.draw_networkx_edges(G, pos, ax=ax, edge_color=PALETTE[1],
                           arrows=True, arrowsize=20, width=2,
                           connectionstyle="arc3,rad=0.1")
    nx.draw_networkx_labels(G, pos, ax=ax, font_color="white",
                            font_size=9, font_weight="bold")
    fig.tight_layout()
    return fig


# ── Timeline ──────────────────────────────────────────────────────────────────
def timeline(payload, w, h):
    title  = payload.get("title", "Timeline")
    events = payload.get("events") or payload.get("data") or [
        {"label": "Q1 2024", "value": 1}, {"label": "Q2 2024", "value": 2},
        {"label": "Q3 2024", "value": 3}, {"label": "Q4 2024", "value": 4},
    ]
    labels = [str(e.get("label") or e.get("name") or f"Event {i}") for i, e in enumerate(events)]

    fig, ax = plt.subplots(figsize=(w, h))
    fig.patch.set_facecolor(BG); ax.set_facecolor(BG); ax.axis("off")
    ax.set_title(title, fontsize=13, fontweight="bold", color=TEXT_DARK, pad=14)

    n = len(labels)
    ax.axhline(0.5, color=PALETTE[0], linewidth=3, alpha=0.5, zorder=1)
    for i, lbl in enumerate(labels):
        x = i / max(n - 1, 1)
        ax.scatter(x, 0.5, s=180, color=PALETTE[i % len(PALETTE)], zorder=3,
                   edgecolors="white", linewidths=2)
        y_off = 0.18 if i % 2 == 0 else -0.18
        ax.text(x, 0.5 + y_off, textwrap.fill(lbl, 12),
                ha="center", va="center", fontsize=9,
                color=TEXT_DARK, fontweight="500",
                bbox=dict(boxstyle="round,pad=0.3", facecolor=BG,
                          edgecolor=GRID_CLR, linewidth=0.8))
    ax.set_xlim(-0.1, 1.1); ax.set_ylim(0, 1)
    fig.tight_layout()
    return fig


# ── Mind Map ──────────────────────────────────────────────────────────────────
def mind_map(payload, w, h):
    import networkx as nx

    title   = payload.get("title", "Mind Map")
    central = payload.get("central") or title
    branches = payload.get("branches") or ["Topic A","Topic B","Topic C","Topic D"]

    G = nx.Graph()
    G.add_node(central)
    for b in branches: G.add_edge(central, b)

    pos = nx.spring_layout(G, seed=7)
    fig, ax = plt.subplots(figsize=(w, h))
    fig.patch.set_facecolor(BG); ax.set_facecolor(BG); ax.axis("off")
    ax.set_title(title, fontsize=13, fontweight="bold", color=TEXT_DARK, pad=14)

    nx.draw_networkx_edges(G, pos, ax=ax, edge_color=GRID_CLR, width=2)
    nx.draw_networkx_nodes(G, pos, ax=ax,
        nodelist=[central],    node_color=PALETTE[0], node_size=4000)
    nx.draw_networkx_nodes(G, pos, ax=ax,
        nodelist=branches,     node_color=PALETTE[1], node_size=2000)
    nx.draw_networkx_labels(G, pos, ax=ax,
        labels={n: textwrap.fill(n, 10) for n in G.nodes()},
        font_color="white", font_size=9, font_weight="bold")
    fig.tight_layout()
    return fig


# ── Network graph ─────────────────────────────────────────────────────────────
def network_graph(payload, w, h):
    import networkx as nx

    title  = payload.get("title", "Network")
    nodes  = payload.get("nodes") or [f"Node {i}" for i in range(7)]
    edges  = payload.get("edges") or [[0,1],[1,2],[0,2],[2,3],[3,4],[4,5],[5,6],[1,5]]

    G = nx.Graph()
    for n in nodes: G.add_node(n)
    for e in edges:
        if len(e) >= 2: G.add_edge(nodes[e[0]], nodes[e[1]])

    pos = nx.kamada_kawai_layout(G)
    fig, ax = plt.subplots(figsize=(w, h))
    fig.patch.set_facecolor(BG); ax.set_facecolor(BG); ax.axis("off")
    ax.set_title(title, fontsize=13, fontweight="bold", color=TEXT_DARK, pad=14)

    centrality = nx.degree_centrality(G)
    sizes  = [1500 + 3000 * centrality[n] for n in G.nodes()]
    colors = [PALETTE[i % len(PALETTE)] for i in range(len(G.nodes()))]
    nx.draw_networkx_edges(G, pos, ax=ax, edge_color=GRID_CLR, width=1.5, alpha=0.7)
    nx.draw_networkx_nodes(G, pos, ax=ax, node_size=sizes, node_color=colors, alpha=0.9)
    nx.draw_networkx_labels(G, pos, ax=ax, font_color="white", font_size=8, font_weight="bold")
    fig.tight_layout()
    return fig


# ─── Registry ─────────────────────────────────────────────────────────────────
RENDERER_MAP = {
    "bar":            bar_chart,
    "barchart":       bar_chart,
    "line":           line_chart,
    "linechart":      line_chart,
    "pie":            pie_chart,
    "piechart":       pie_chart,
    "donut":          lambda p, w, h: pie_chart({**p, "donut": True}, w, h),
    "scatter":        scatter_plot,
    "scatterplot":    scatter_plot,
    "histogram":      histogram,
    "heatmap":        heatmap,
    "area":           area_chart,
    "area_chart":     area_chart,
    "funnel":         funnel_chart,
    "funnel_chart":   funnel_chart,
    "flowchart":      flowchart,
    "flow":           flowchart,
    "timeline":       timeline,
    "mind_map":       mind_map,
    "mindmap":        mind_map,
    "network":        network_graph,
    "network_graph":  network_graph,
}
