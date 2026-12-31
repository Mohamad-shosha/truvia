"""
TRUVIA (NextRisk AI) — Executive Developer API Reference PDF Generator
Reads docs/api-docs/grc_api_spec.json, renders a Stripe/Linear-grade multi-page
HTML guide with Google Fonts (Plus Jakarta Sans, Inter, JetBrains Mono),
syntax-highlighted JSON, auto-generated Table of Contents, per-module page breaks,
and compiles docs/TRUVIA_GRC_API_Documentation.pdf via Headless Chrome.
"""

import html
import json
import re
import subprocess
import sys
from pathlib import Path

WORKSPACE = Path(__file__).resolve().parent.parent
SPEC_PATH = WORKSPACE / "docs" / "api-docs" / "grc_api_spec.json"
HTML_OUTPUT = WORKSPACE / "docs" / "TRUVIA_GRC_API_Documentation.html"
PDF_OUTPUT = WORKSPACE / "docs" / "TRUVIA_GRC_API_Documentation.pdf"
CHROME_PATH = r"C:\Program Files\Google\Chrome\Application\chrome.exe"

METHOD_META = {
    "GET":    ("#0f766e", "#ccfbf1", "#14b8a6"),
    "POST":   ("#1d4ed8", "#dbeafe", "#3b82f6"),
    "PUT":    ("#b45309", "#fef3c7", "#f59e0b"),
    "PATCH":  ("#7e22ce", "#f3e8ff", "#a855f7"),
    "DELETE": ("#b91c1c", "#fee2e2", "#ef4444"),
}


def esc(val) -> str:
    return html.escape(str(val))


def highlight_json(obj) -> str:
    if obj is None:
        return ""
    if isinstance(obj, str):
        return esc(obj)
    raw = html.escape(json.dumps(obj, indent=2, ensure_ascii=False))
    # Highlight JSON keys, strings, booleans/null, numbers
    raw = re.sub(r'(&quot;[^&]*?&quot;)(\s*:)', r'<span class="jk">\1</span>\2', raw)
    raw = re.sub(r'(:\s*)(&quot;[^&]*?&quot;)', r'\1<span class="js">\2</span>', raw)
    raw = re.sub(r'(:\s*)(true|false|null)\b', r'\1<span class="jb">\2</span>', raw)
    raw = re.sub(r'(:\s*)(-?\d+(?:\.\d+)?)', r'\1<span class="jn">\2</span>', raw)
    return raw


def method_badge(method: str) -> str:
    m = method.upper()
    fg, bg, _ = METHOD_META.get(m, ("#334155", "#e2e8f0", "#94a3b8"))
    return f'<span class="method" style="color:{fg};background:{bg};">{esc(m)}</span>'


def method_accent(method: str) -> str:
    return METHOD_META.get(method.upper(), ("#334155", "#e2e8f0", "#94a3b8"))[2]


def clean_module_name(name: str) -> str:
    return name.split(":", 1)[-1].strip() if ":" in name else name


def render_params(params: list) -> str:
    if not params:
        return ""
    rows = []
    for p in params:
        badge = '<span class="req">Required</span>' if p.get("required") else '<span class="opt">Optional</span>'
        rows.append(
            f"<tr><td><code>{esc(p['name'])}</code></td>"
            f"<td><span class='in-tag'>{esc(p['in'])}</span></td>"
            f"<td><code>{esc(p['type'])}</code></td>"
            f"<td>{badge}</td>"
            f"<td>{esc(p['desc'])}</td></tr>"
        )
    return (
        '<table class="data-table"><thead><tr>'
        '<th style="width:24%">Parameter</th><th style="width:9%">In</th>'
        '<th style="width:17%">Type</th><th style="width:11%">Status</th><th>Description</th>'
        f'</tr></thead><tbody>{"".join(rows)}</tbody></table>'
    )


def render_endpoint(ep: dict) -> str:
    has_req = ep.get("requestBody") is not None
    has_res = ep.get("responseBody") is not None
    accent = method_accent(ep["method"])

    blocks = []
    if has_req:
        blocks.append(
            '<div class="code-box">'
            '<div class="code-bar"><span class="dot dot-req"></span>Request Body · application/json</div>'
            f'<pre><code>{highlight_json(ep["requestBody"])}</code></pre>'
            '</div>'
        )
    if has_res:
        blocks.append(
            '<div class="code-box">'
            f'<div class="code-bar"><span class="dot dot-res"></span>Response · {esc(ep["responseStatus"])}</div>'
            f'<pre><code>{highlight_json(ep["responseBody"])}</code></pre>'
            '</div>'
        )

    if blocks:
        grid_cls = "code-grid two-col" if (has_req and has_res) else "code-grid"
        body_html = f'<div class="{grid_cls}">{"".join(blocks)}</div>'
    else:
        body_html = f'<div class="empty-res">Response: <strong>{esc(ep["responseStatus"])}</strong></div>'

    return f"""
    <article class="ep-card" style="border-left: 3.5px solid {accent};">
      <div class="ep-top">
        <div class="ep-route">{method_badge(ep['method'])} <code class="ep-path">{esc(ep['path'])}</code></div>
        <span class="pill pill-{esc(ep['access']).lower()}">{esc(ep['access'])}</span>
      </div>
      <div class="ep-desc">{esc(ep['summary'])}</div>
      {render_params(ep.get('params', []))}
      {body_html}
    </article>
    """


def render_module(idx: int, mod: dict) -> str:
    num = f"{idx:02d}"
    ep_count = sum(len(g.get("endpoints", [])) for g in mod.get("groups", []))
    name = clean_module_name(mod["name"])

    ui_rows = "".join(
        f"<tr><td><strong>{esc(u['ui'])}</strong></td>"
        f"<td><span class='method-mini'>{esc(u['method'])}</span></td>"
        f"<td><code>{esc(u['path'])}</code></td></tr>"
        for u in mod.get("uiMap", [])
    )

    groups_html = []
    for g in mod.get("groups", []):
        eps = "".join(render_endpoint(e) for e in g.get("endpoints", []))
        groups_html.append(f'<h3 class="section-heading">{esc(g["title"])}</h3>{eps}')

    enum_cards = "".join(
        f'<div class="enum-card"><div class="enum-name">{esc(k)}</div>'
        f'<div class="enum-vals">{"".join(f"<span class=chip>{esc(v)}</span>" for v in vals)}</div></div>'
        for k, vals in mod.get("enums", {}).items()
    )

    return f"""
    <section class="module-page">
      <div class="mod-banner">
        <div class="mod-banner-left">
          <div class="mod-num">MODULE {num}</div>
          <h2>{esc(name)}</h2>
          <p>{esc(mod['description'])}</p>
        </div>
        <div class="mod-stat">
          <div class="mod-stat-num">{ep_count}</div>
          <div class="mod-stat-lbl">Endpoints</div>
        </div>
      </div>

      <div class="rbac-card">
        <div class="rbac-row"><span class="rbac-tag rbac-read">READ</span><span>{esc(mod['rbac']['read'])}</span></div>
        <div class="rbac-row"><span class="rbac-tag rbac-write">WRITE</span><span>{esc(mod['rbac']['write'])}</span></div>
      </div>

      <h3 class="section-heading">Screen-to-API Cheat Sheet</h3>
      <table class="data-table">
        <thead><tr><th>UI Screen / Button / Modal</th><th style="width:19%">Method</th><th style="width:31%">Endpoint</th></tr></thead>
        <tbody>{ui_rows}</tbody>
      </table>

      {"".join(groups_html)}

      <h3 class="section-heading">Dropdown &amp; Enum Reference</h3>
      <div class="enum-grid">{enum_cards}</div>
    </section>
    """


def build_html(spec: dict) -> str:
    modules = spec.get("modules", [])
    total_eps = sum(
        len(g.get("endpoints", []))
        for m in modules
        for g in m.get("groups", [])
    )

    toc_items = "".join(
        f"""<div class="toc-item">
          <span class="toc-num">{i:02d}</span>
          <div class="toc-body">
            <div class="toc-title">{esc(clean_module_name(m['name']))}</div>
            <div class="toc-sub">{esc(m['description'])}</div>
          </div>
          <span class="toc-count">{sum(len(g.get('endpoints', [])) for g in m.get('groups', []))} APIs</span>
        </div>"""
        for i, m in enumerate(modules, start=1)
    )

    changelog_rows = "".join(
        f"<tr><td><strong>v{esc(c['version'])}</strong></td><td>{esc(c['date'])}</td>"
        f"<td><strong>{esc(c['module'])}</strong></td><td>{esc(c['summary'])}</td></tr>"
        for c in spec.get("changelog", [])
    )

    modules_html = "".join(render_module(i, m) for i, m in enumerate(modules, start=1))

    return f"""<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8" />
<title>{esc(spec['title'])}</title>
<link rel="preconnect" href="https://fonts.googleapis.com" />
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin />
<link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&family=JetBrains+Mono:wght@400;500;600;700&family=Plus+Jakarta+Sans:wght@600;700;800&display=swap" rel="stylesheet" />
<style>
  @page {{
    size: A4;
    margin: 15mm 13mm 17mm 13mm;
    @bottom-left {{
      content: "TRUVIA · GRC API Reference";
      font-family: 'Inter', 'Segoe UI', sans-serif;
      font-size: 8pt;
      color: #94a3b8;
    }}
    @bottom-center {{
      content: "Mohamed Shosha";
      font-family: 'Plus Jakarta Sans', 'Segoe UI', sans-serif;
      font-size: 8.5pt;
      font-weight: 700;
      color: #475569;
      letter-spacing: 0.3px;
    }}
    @bottom-right {{
      content: "Page " counter(page) " / " counter(pages);
      font-family: 'Inter', 'Segoe UI', sans-serif;
      font-size: 8pt;
      color: #94a3b8;
    }}
  }}
  @page :first {{
    margin: 0;
    @bottom-left {{ content: none; }}
    @bottom-center {{ content: none; }}
    @bottom-right {{ content: none; }}
  }}

  * {{ box-sizing: border-box; }}
  body {{
    font-family: 'Inter', 'Segoe UI', -apple-system, sans-serif;
    color: #1e293b;
    background: #ffffff;
    margin: 0;
    font-size: 10.5px;
    line-height: 1.55;
    -webkit-font-smoothing: antialiased;
  }}

  /* ---------- Cover Page ---------- */
  .cover-page {{
    height: 297mm;
    overflow: hidden;
    display: flex;
    flex-direction: column;
    justify-content: space-between;
    padding: 16mm 15mm 14mm 15mm;
    background:
      radial-gradient(600px 420px at 95% 8%, rgba(20, 184, 166, 0.22), transparent 65%),
      radial-gradient(500px 400px at 5% 92%, rgba(16, 185, 129, 0.14), transparent 65%),
      linear-gradient(160deg, #042f2e 0%, #064e3b 48%, #0f172a 100%);
    color: #ffffff;
    page-break-after: always;
  }}
  .cover-top {{ display: flex; justify-content: space-between; align-items: center; }}
  .brand-lockup {{ display: flex; align-items: center; gap: 11px; }}
  .brand-name {{
    font-family: 'Plus Jakarta Sans', sans-serif;
    font-size: 16px; font-weight: 800; letter-spacing: 2.2px;
  }}
  .brand-tag {{
    font-size: 9.5px; font-weight: 600; letter-spacing: 0.8px; text-transform: uppercase;
    padding: 5px 12px; border-radius: 999px;
    background: rgba(255,255,255,0.12); border: 1px solid rgba(255,255,255,0.2);
  }}

  .cover-main {{ margin: 14px 0 10px; }}
  .cover-kicker {{
    font-family: 'JetBrains Mono', monospace;
    font-size: 9.5px; font-weight: 600; color: #5eead4; letter-spacing: 1.5px;
    text-transform: uppercase; margin-bottom: 8px;
  }}
  .cover-main h1 {{
    font-family: 'Plus Jakarta Sans', sans-serif;
    font-size: 30px; font-weight: 800; line-height: 1.15; letter-spacing: -0.6px;
    margin: 0 0 8px;
  }}
  .cover-main p {{
    font-size: 12px; color: #cbd5e1; max-width: 540px; margin: 0 0 16px; line-height: 1.55;
  }}

  .cover-stats {{
    display: grid; grid-template-columns: repeat(4, 1fr); gap: 10px; margin-bottom: 16px;
  }}
  .cstat {{
    background: rgba(255,255,255,0.08);
    border: 1px solid rgba(255,255,255,0.14);
    border-radius: 10px;
    padding: 10px 12px;
  }}
  .cstat-val {{
    font-family: 'Plus Jakarta Sans', sans-serif;
    font-size: 17px; font-weight: 800; color: #ffffff; margin-bottom: 2px;
  }}
  .cstat-lbl {{ font-size: 9px; color: #99f6e4; text-transform: uppercase; letter-spacing: 0.6px; }}

  .toc-box {{
    background: rgba(15, 23, 42, 0.45);
    border: 1px solid rgba(255,255,255,0.14);
    border-radius: 12px;
    padding: 12px 14px;
  }}
  .toc-head {{
    font-family: 'Plus Jakarta Sans', sans-serif;
    font-size: 10px; font-weight: 700; text-transform: uppercase; letter-spacing: 1px;
    color: #5eead4; margin-bottom: 9px;
  }}
  .toc-grid {{
    display: grid;
    grid-template-columns: repeat(2, 1fr);
    gap: 7px;
  }}
  .toc-item {{
    display: flex; align-items: center; gap: 8px;
    padding: 7px 9px; border-radius: 8px;
    background: rgba(255,255,255,0.055);
    border: 1px solid rgba(255,255,255,0.07);
    min-width: 0;
  }}
  .toc-num {{
    font-family: 'JetBrains Mono', monospace; font-weight: 700; font-size: 9.5px;
    color: #042f2e; background: #5eead4; padding: 3px 6px; border-radius: 5px;
    flex-shrink: 0;
  }}
  .toc-body {{ flex: 1; min-width: 0; }}
  .toc-title {{
    font-family: 'Plus Jakarta Sans', sans-serif; font-weight: 700; font-size: 10px;
    color: #ffffff; line-height: 1.25; margin-bottom: 2px;
    white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
  }}
  .toc-sub {{
    font-size: 8px; color: #cbd5e1; line-height: 1.3;
    display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;
  }}
  .toc-count {{
    font-family: 'JetBrains Mono', monospace; font-size: 8.5px; font-weight: 600;
    color: #99f6e4; background: rgba(20,184,166,0.18); padding: 2px 7px; border-radius: 999px;
    flex-shrink: 0; white-space: nowrap;
  }}

  .cover-footer {{
    display: flex; justify-content: space-between; align-items: flex-end;
    border-top: 1px solid rgba(255,255,255,0.16); padding-top: 14px;
  }}
  .author-label {{ font-size: 9px; text-transform: uppercase; letter-spacing: 1px; color: #99f6e4; }}
  .author-name {{
    font-family: 'Plus Jakarta Sans', sans-serif; font-size: 16px; font-weight: 800; color: #ffffff;
  }}
  .cover-date {{ font-family: 'JetBrains Mono', monospace; font-size: 10px; color: #cbd5e1; }}

  /* ---------- Inner Pages ---------- */
  .inner-wrap {{ padding: 0; }}
  .guide-title {{
    font-family: 'Plus Jakarta Sans', sans-serif;
    font-size: 19px; font-weight: 800; color: #064e3b; margin: 0 0 4px;
  }}
  .guide-sub {{ color: #64748b; margin: 0 0 16px; font-size: 11px; }}

  .quickstart {{ display: grid; grid-template-columns: 1fr 1fr; gap: 14px; margin-bottom: 18px; }}
  .qs-card {{
    background: #f8fafc; border: 1px solid #e2e8f0; border-top: 3px solid #0d9488;
    border-radius: 10px; padding: 13px 15px;
  }}
  .qs-card h4 {{
    font-family: 'Plus Jakarta Sans', sans-serif;
    margin: 0 0 6px; font-size: 11px; color: #0f766e; text-transform: uppercase; letter-spacing: 0.5px;
  }}
  .qs-card p {{ margin: 0 0 8px; color: #475569; font-size: 10px; }}

  .status-grid {{ display: grid; grid-template-columns: repeat(4, 1fr); gap: 8px; margin: 8px 0 18px; }}
  .st-pill {{
    border: 1px solid #e2e8f0; border-radius: 8px; padding: 7px 10px; background: #ffffff;
  }}
  .st-code {{ font-family: 'JetBrains Mono', monospace; font-weight: 700; font-size: 10.5px; color: #0f766e; }}
  .st-code.err {{ color: #b91c1c; }}
  .st-desc {{ font-size: 9px; color: #64748b; }}

  code {{
    font-family: 'JetBrains Mono', Consolas, monospace;
    font-size: 9.2px; background: #f1f5f9; padding: 1.5px 5px; border-radius: 4px; color: #0f172a;
  }}
  pre {{
    background: #f8fafc; color: #1e293b; border: 1px solid #e2e8f0;
    padding: 9px 11px; border-radius: 0 0 8px 8px;
    margin: 0; font-size: 8.6px; line-height: 1.46;
    white-space: pre-wrap; word-break: break-word;
  }}
  .qs-card pre {{ border-radius: 7px; }}
  pre code {{ background: transparent; color: inherit; padding: 0; font-size: inherit; }}
  .jk {{ color: #0f766e; font-weight: 600; }}
  .js {{ color: #15803d; }}
  .jn {{ color: #b45309; font-weight: 600; }}
  .jb {{ color: #7e22ce; font-weight: 600; }}

  /* ---------- Module Pages ---------- */
  .module-page {{ page-break-before: always; }}
  .mod-banner {{
    display: flex; justify-content: space-between; align-items: center; gap: 16px;
    background: linear-gradient(120deg, #064e3b 0%, #0f766e 100%);
    color: #ffffff; padding: 18px 22px; border-radius: 12px; margin-bottom: 12px;
    break-after: avoid;
  }}
  .mod-num {{
    font-family: 'JetBrains Mono', monospace; font-size: 9px; font-weight: 700;
    color: #5eead4; letter-spacing: 1.4px; margin-bottom: 4px;
  }}
  .mod-banner h2 {{
    font-family: 'Plus Jakarta Sans', sans-serif; margin: 0 0 4px; font-size: 18px; font-weight: 800;
  }}
  .mod-banner p {{ margin: 0; color: #ccfbf1; font-size: 10.5px; }}
  .mod-stat {{
    text-align: center; background: rgba(255,255,255,0.14);
    border: 1px solid rgba(255,255,255,0.22); border-radius: 10px;
    padding: 8px 16px; min-width: 82px;
  }}
  .mod-stat-num {{ font-family: 'Plus Jakarta Sans', sans-serif; font-size: 20px; font-weight: 800; line-height: 1.1; }}
  .mod-stat-lbl {{ font-size: 8.5px; text-transform: uppercase; letter-spacing: 0.6px; color: #99f6e4; }}

  .rbac-card {{
    display: flex; flex-direction: column; gap: 6px;
    background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 9px;
    padding: 10px 14px; font-size: 9.8px; color: #334155; margin-bottom: 14px;
  }}
  .rbac-row {{ display: flex; align-items: center; gap: 8px; }}
  .rbac-tag {{
    font-family: 'JetBrains Mono', monospace; font-size: 8.5px; font-weight: 700;
    padding: 2px 7px; border-radius: 4px; min-width: 48px; text-align: center;
  }}
  .rbac-read {{ background: #e0f2fe; color: #0369a1; }}
  .rbac-write {{ background: #fef3c7; color: #92400e; }}

  .section-heading {{
    font-family: 'Plus Jakarta Sans', sans-serif;
    margin: 20px 0 9px; font-size: 13px; font-weight: 800; color: #0f172a;
    border-bottom: 2px solid #e2e8f0; padding-bottom: 5px;
    break-after: avoid;
  }}

  .data-table {{ width: 100%; border-collapse: collapse; margin: 6px 0 12px; font-size: 9.6px; }}
  .data-table th, .data-table td {{ border: 1px solid #e2e8f0; padding: 6.5px 9px; text-align: left; vertical-align: top; }}
  .data-table th {{ background: #f1f5f9; font-weight: 700; color: #334155; font-family: 'Plus Jakarta Sans', sans-serif; }}
  .data-table tbody tr:nth-child(even) {{ background: #fafcff; }}
  .in-tag {{ font-family: 'JetBrains Mono', monospace; font-size: 8.5px; color: #475569; }}
  .method-mini {{ font-family: 'JetBrains Mono', monospace; font-weight: 700; font-size: 9px; color: #0f766e; }}
  .req {{ color: #b91c1c; font-weight: 700; font-size: 8.8px; }}
  .opt {{ color: #64748b; font-size: 8.8px; }}

  .ep-card {{
    border: 1px solid #e2e8f0;
    border-radius: 10px;
    padding: 12px 14px;
    margin-bottom: 13px;
    background: #ffffff;
    box-shadow: 0 1px 2px rgba(15, 23, 42, 0.04);
    break-inside: avoid;
  }}
  .ep-top {{ display: flex; justify-content: space-between; align-items: center; margin-bottom: 5px; }}
  .ep-route {{ display: flex; align-items: center; gap: 8px; }}
  .method {{ font-family: 'JetBrains Mono', monospace; font-weight: 700; font-size: 9.5px; padding: 3px 8px; border-radius: 5px; }}
  .ep-path {{ font-size: 10.5px; font-weight: 600; background: #f1f5f9; padding: 3px 8px; }}
  .pill {{ font-family: 'JetBrains Mono', monospace; font-size: 8.5px; font-weight: 700; padding: 3px 9px; border-radius: 999px; }}
  .pill-read {{ background: #e0f2fe; color: #0369a1; }}
  .pill-write {{ background: #fef3c7; color: #92400e; }}
  .ep-desc {{ color: #334155; font-weight: 500; margin-bottom: 7px; font-size: 10.5px; }}

  .code-grid {{ display: grid; grid-template-columns: 1fr; gap: 10px; margin-top: 7px; }}
  .code-grid.two-col {{ grid-template-columns: 1fr 1fr; }}
  .code-bar {{
    display: flex; align-items: center; gap: 6px;
    background: #f1f5f9; border: 1px solid #e2e8f0; border-bottom: none;
    border-radius: 8px 8px 0 0; padding: 4.5px 10px;
    font-family: 'Plus Jakarta Sans', sans-serif; font-size: 9px; font-weight: 700;
    color: #334155; text-transform: uppercase; letter-spacing: 0.4px;
  }}
  .dot {{ width: 6px; height: 6px; border-radius: 50%; display: inline-block; }}
  .dot-req {{ background: #3b82f6; }}
  .dot-res {{ background: #10b981; }}
  .empty-res {{ font-size: 9.8px; color: #475569; margin-top: 5px; }}

  .enum-grid {{ display: grid; grid-template-columns: 1fr 1fr; gap: 10px; break-inside: avoid; }}
  .enum-card {{ border: 1px solid #e2e8f0; border-radius: 9px; padding: 10px 12px; background: #f8fafc; }}
  .enum-name {{ font-family: 'Plus Jakarta Sans', sans-serif; font-weight: 700; font-size: 10px; color: #0f766e; margin-bottom: 6px; }}
  .enum-vals {{ display: flex; flex-wrap: wrap; gap: 5px; }}
  .chip {{ font-family: 'JetBrains Mono', monospace; font-size: 8.5px; background: #ffffff; border: 1px solid #cbd5e1; padding: 2px 6px; border-radius: 5px; }}
</style>
</head>
<body>

  <!-- COVER PAGE -->
  <section class="cover-page">
    <div class="cover-top">
      <div class="brand-lockup">
        <svg width="30" height="30" viewBox="0 0 32 32" fill="none">
          <rect width="32" height="32" rx="8" fill="rgba(255,255,255,0.14)"/>
          <path d="M16 5L25 9V16.5C25 21.8 21.1 25.8 16 27.5C10.9 25.8 7 21.8 7 16.5V9L16 5Z" fill="#5eead4" fill-opacity="0.25" stroke="#5eead4" stroke-width="2"/>
          <path d="M12.5 16.2L15 18.7L20 13.5" stroke="#ffffff" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/>
        </svg>
        <span class="brand-name">TRUVIA</span>
      </div>
      <span class="brand-tag">GRC Backend API · v{esc(spec['version'])}</span>
    </div>

    <div class="cover-main">
      <div class="cover-kicker">FRONTEND INTEGRATION REFERENCE</div>
      <h1>{esc(spec['title'])}</h1>
      <p>{esc(spec['subtitle'])}. Living document updated automatically after every completed GRC backend module.</p>

      <div class="cover-stats">
        <div class="cstat"><div class="cstat-val">{len(modules)}</div><div class="cstat-lbl">Modules Ready</div></div>
        <div class="cstat"><div class="cstat-val">{total_eps}</div><div class="cstat-lbl">REST Endpoints</div></div>
        <div class="cstat"><div class="cstat-val">JWT</div><div class="cstat-lbl">Bearer Auth</div></div>
        <div class="cstat"><div class="cstat-val">v{esc(spec['version'])}</div><div class="cstat-lbl">Release</div></div>
      </div>

      <div class="toc-box">
        <div class="toc-head">Included GRC Modules</div>
        <div class="toc-grid">
          {toc_items}
        </div>
      </div>
    </div>

    <div class="cover-footer">
      <div>
        <div class="author-label">Prepared By</div>
        <div class="author-name">Mohamed Shosha</div>
      </div>
      <div class="cover-date">Updated · {esc(spec['lastUpdated'])}</div>
    </div>
  </section>

  <!-- QUICK START PAGE -->
  <section class="inner-wrap">
    <h2 class="guide-title">Quick Integration Guide</h2>
    <p class="guide-sub">Everything needed to connect the frontend to the TRUVIA GRC backend at <code>{esc(spec['baseUrl'])}</code>.</p>

    <div class="quickstart">
      <div class="qs-card">
        <h4>1. Authentication Header</h4>
        <p>Obtain a JWT from <code>POST /api/auth/login</code> and include it on every request:</p>
        <pre><code>{esc(spec['authHeader'])}
Content-Type: application/json</code></pre>
      </div>
      <div class="qs-card">
        <h4>2. Standard Error Format</h4>
        <p>All 4xx/5xx responses return this predictable JSON shape:</p>
        <pre><code>{highlight_json(spec['errorFormat'])}</code></pre>
      </div>
    </div>

    <h3 class="section-heading">HTTP Status Codes</h3>
    <div class="status-grid">
      <div class="st-pill"><div class="st-code">200 / 201</div><div class="st-desc">Success / Created</div></div>
      <div class="st-pill"><div class="st-code">204</div><div class="st-desc">Deleted (Empty body)</div></div>
      <div class="st-pill"><div class="st-code err">400 / 409</div><div class="st-desc">Validation / Duplicate</div></div>
      <div class="st-pill"><div class="st-code err">401 / 403 / 404</div><div class="st-desc">Auth / Role / Missing</div></div>
    </div>

    <h3 class="section-heading">Document Changelog</h3>
    <table class="data-table">
      <thead><tr><th style="width:10%">Version</th><th style="width:14%">Date</th><th style="width:26%">Module</th><th>Highlights</th></tr></thead>
      <tbody>{changelog_rows}</tbody>
    </table>
  </section>

  <!-- MODULES -->
  {modules_html}

</body>
</html>
"""


def main() -> None:
    spec = json.loads(SPEC_PATH.read_text(encoding="utf-8"))
    HTML_OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    HTML_OUTPUT.write_text(build_html(spec), encoding="utf-8")

    cmd = [
        CHROME_PATH,
        "--headless=new",
        "--disable-gpu",
        "--no-sandbox",
        "--no-pdf-header-footer",
        "--virtual-time-budget=5000",
        f"--print-to-pdf={PDF_OUTPUT}",
        HTML_OUTPUT.as_uri(),
    ]
    res = subprocess.run(cmd, capture_output=True, text=True)
    if res.returncode != 0 or not PDF_OUTPUT.exists():
        print("PDF generation failed:", res.stderr, file=sys.stderr)
        sys.exit(1)
    print(f"Generated executive PDF: {PDF_OUTPUT} ({PDF_OUTPUT.stat().st_size:,} bytes)")


if __name__ == "__main__":
    main()
