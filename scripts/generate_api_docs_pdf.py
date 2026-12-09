"""
TRUVIA (NextRisk AI) — Clean Frontend API Integration PDF Generator
Reads docs/api-docs/grc_api_spec.json, renders a simple, scannable HTML guide
(Screen-to-API Cheat Sheet + side-by-side Request/Response JSON), and compiles
docs/TRUVIA_GRC_API_Documentation.pdf via Headless Chrome.
"""

import html
import json
import subprocess
import sys
from pathlib import Path

WORKSPACE = Path(__file__).resolve().parent.parent
SPEC_PATH = WORKSPACE / "docs" / "api-docs" / "grc_api_spec.json"
HTML_OUTPUT = WORKSPACE / "docs" / "TRUVIA_GRC_API_Documentation.html"
PDF_OUTPUT = WORKSPACE / "docs" / "TRUVIA_GRC_API_Documentation.pdf"
CHROME_PATH = r"C:\Program Files\Google\Chrome\Application\chrome.exe"


def esc(val) -> str:
    return html.escape(str(val))


def fmt_json(obj) -> str:
    if obj is None:
        return ""
    if isinstance(obj, str):
        return esc(obj)
    return esc(json.dumps(obj, indent=2, ensure_ascii=False))


def method_badge(method: str) -> str:
    m = method.upper()
    colors = {
        "GET": ("#0f766e", "#ccfbf1"),
        "POST": ("#1d4ed8", "#dbeafe"),
        "PUT": ("#b45309", "#fef3c7"),
        "PATCH": ("#7e22ce", "#f3e8ff"),
        "DELETE": ("#b91c1c", "#fee2e2"),
    }
    fg, bg = colors.get(m, ("#334155", "#e2e8f0"))
    return f'<span class="method" style="color:{fg};background:{bg};">{esc(m)}</span>'


def render_params(params: list) -> str:
    if not params:
        return ""
    rows = []
    for p in params:
        badge = '<span class="req">req</span>' if p.get("required") else '<span class="opt">opt</span>'
        rows.append(
            f"<tr><td><code>{esc(p['name'])}</code> {badge}</td>"
            f"<td>{esc(p['in'])}</td>"
            f"<td><code>{esc(p['type'])}</code></td>"
            f"<td>{esc(p['desc'])}</td></tr>"
        )
    return (
        '<table class="mini-table"><thead><tr>'
        '<th style="width:28%">Param</th><th style="width:10%">In</th>'
        '<th style="width:18%">Type</th><th>Notes</th>'
        f'</tr></thead><tbody>{"".join(rows)}</tbody></table>'
    )


def render_endpoint(ep: dict) -> str:
    has_req = ep.get("requestBody") is not None
    has_res = ep.get("responseBody") is not None

    blocks = []
    if has_req:
        blocks.append(
            '<div class="code-box">'
            '<div class="code-title">Request JSON</div>'
            f'<pre><code>{fmt_json(ep["requestBody"])}</code></pre>'
            '</div>'
        )
    if has_res:
        blocks.append(
            '<div class="code-box">'
            f'<div class="code-title">Response · {esc(ep["responseStatus"])}</div>'
            f'<pre><code>{fmt_json(ep["responseBody"])}</code></pre>'
            '</div>'
        )

    if blocks:
        grid_cls = "code-grid two-col" if (has_req and has_res) else "code-grid"
        body_html = f'<div class="{grid_cls}">{"".join(blocks)}</div>'
    else:
        body_html = f'<div class="empty-res">Returns <strong>{esc(ep["responseStatus"])}</strong></div>'

    return f"""
    <div class="ep-card">
      <div class="ep-top">
        <div class="ep-route">{method_badge(ep['method'])} <code class="ep-path">{esc(ep['path'])}</code></div>
        <span class="pill pill-{esc(ep['access']).lower()}">{esc(ep['access'])}</span>
      </div>
      <div class="ep-desc">{esc(ep['summary'])}</div>
      {render_params(ep.get('params', []))}
      {body_html}
    </div>
    """


def render_module(mod: dict) -> str:
    ui_rows = "".join(
        f"<tr><td><strong>{esc(u['ui'])}</strong></td>"
        f"<td><code>{esc(u['method'])}</code></td>"
        f"<td><code>{esc(u['path'])}</code></td></tr>"
        for u in mod.get("uiMap", [])
    )

    groups_html = []
    for g in mod.get("groups", []):
        eps = "".join(render_endpoint(e) for e in g.get("endpoints", []))
        groups_html.append(f'<h3 class="group-title">{esc(g["title"])}</h3>{eps}')

    enum_cards = "".join(
        f'<div class="enum-card"><div class="enum-name">{esc(k)}</div>'
        f'<div class="enum-vals">{"".join(f"<span class=chip>{esc(v)}</span>" for v in vals)}</div></div>'
        for k, vals in mod.get("enums", {}).items()
    )

    return f"""
    <section class="module">
      <div class="mod-header">
        <div>
          <h2>{esc(mod['name'])}</h2>
          <p>{esc(mod['description'])}</p>
        </div>
        <div class="mod-tags">
          <div>Branch: <code>{esc(mod['branch'])}</code></div>
          <div>DB: <code>{esc(mod['migration'])}</code></div>
        </div>
      </div>

      <div class="rbac-strip">
        <span><strong>READ:</strong> {esc(mod['rbac']['read'])}</span>
        <span><strong>WRITE:</strong> {esc(mod['rbac']['write'])}</span>
      </div>

      <h3 class="group-title">Quick Screen-to-API Cheat Sheet</h3>
      <table class="mini-table">
        <thead><tr><th>UI Screen / Button / Modal</th><th style="width:18%">Method</th><th style="width:32%">Endpoint</th></tr></thead>
        <tbody>{ui_rows}</tbody>
      </table>

      {"".join(groups_html)}

      <h3 class="group-title">Dropdown &amp; Enum Values</h3>
      <div class="enum-grid">{enum_cards}</div>
    </section>
    """


def build_html(spec: dict) -> str:
    total_eps = sum(
        len(e)
        for m in spec.get("modules", [])
        for g in m.get("groups", [])
        for e in [g.get("endpoints", [])]
    )
    changelog_rows = "".join(
        f"<tr><td><strong>v{esc(c['version'])}</strong></td><td>{esc(c['date'])}</td>"
        f"<td><code>{esc(c['branch'])}</code></td><td>{esc(c['module'])}</td><td>{esc(c['summary'])}</td></tr>"
        for c in spec.get("changelog", [])
    )
    modules_html = "".join(render_module(m) for m in spec.get("modules", []))

    return f"""<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8" />
<title>{esc(spec['title'])}</title>
<style>
  @page {{ size: A4; margin: 12mm 11mm; }}
  * {{ box-sizing: border-box; }}
  body {{
    font-family: 'Segoe UI', -apple-system, BlinkMacSystemFont, Roboto, Arial, sans-serif;
    color: #0f172a;
    background: #ffffff;
    margin: 0;
    font-size: 10.5px;
    line-height: 1.42;
  }}
  .hero {{
    background: linear-gradient(135deg, #065f46 0%, #0f766e 100%);
    color: #fff;
    padding: 20px 24px;
    border-radius: 10px;
    margin-bottom: 14px;
  }}
  .hero h1 {{ margin: 0 0 4px; font-size: 20px; }}
  .hero p {{ margin: 0 0 12px; opacity: 0.9; font-size: 11.5px; }}
  .hero-pills {{ display: flex; flex-wrap: wrap; gap: 8px; font-size: 10px; }}
  .hero-pills span {{ background: rgba(255,255,255,0.18); padding: 3px 9px; border-radius: 999px; }}

  .quickstart {{ display: grid; grid-template-columns: 1fr 1fr; gap: 10px; margin-bottom: 14px; }}
  .qs-card {{ background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 8px; padding: 10px 12px; }}
  .qs-card h4 {{ margin: 0 0 5px; font-size: 11px; color: #0f766e; text-transform: uppercase; letter-spacing: 0.4px; }}
  .qs-card p {{ margin: 0 0 6px; color: #475569; }}

  code {{ font-family: Consolas, 'Cascadia Code', monospace; font-size: 9.5px; background: #f1f5f9; padding: 1px 4px; border-radius: 4px; }}
  pre {{
    background: #0f172a; color: #e2e8f0; padding: 8px 10px; border-radius: 6px;
    margin: 4px 0 0; font-size: 8.8px; line-height: 1.35; white-space: pre-wrap; word-break: break-word;
  }}
  pre code {{ background: transparent; color: inherit; padding: 0; font-size: inherit; }}

  .mod-header {{
    display: flex; justify-content: space-between; align-items: flex-start; gap: 12px;
    background: #ecfdf5; border: 1px solid #a7f3d0; border-left: 4px solid #059669;
    padding: 10px 14px; border-radius: 8px; margin: 16px 0 8px;
  }}
  .mod-header h2 {{ margin: 0 0 3px; font-size: 15px; color: #064e3b; }}
  .mod-header p {{ margin: 0; color: #334155; }}
  .mod-tags {{ font-size: 9.5px; text-align: right; white-space: nowrap; color: #065f46; }}

  .rbac-strip {{
    display: flex; flex-direction: column; gap: 3px; background: #f8fafc;
    border: 1px solid #e2e8f0; border-radius: 6px; padding: 7px 10px; font-size: 9.5px; color: #334155;
  }}

  .group-title {{
    margin: 14px 0 6px; font-size: 12px; color: #0f172a;
    border-bottom: 2px solid #e2e8f0; padding-bottom: 3px;
  }}

  .mini-table {{ width: 100%; border-collapse: collapse; margin: 5px 0 8px; font-size: 9.5px; }}
  .mini-table th, .mini-table td {{ border: 1px solid #e2e8f0; padding: 4px 7px; text-align: left; vertical-align: top; }}
  .mini-table th {{ background: #f1f5f9; font-weight: 600; color: #334155; }}
  .req {{ color: #b91c1c; font-weight: 700; font-size: 8.5px; text-transform: uppercase; }}
  .opt {{ color: #64748b; font-size: 8.5px; text-transform: uppercase; }}

  .ep-card {{
    border: 1px solid #cbd5e1; border-radius: 8px; padding: 9px 11px;
    margin-bottom: 9px; background: #fff; page-break-inside: avoid;
  }}
  .ep-top {{ display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px; }}
  .ep-route {{ display: flex; align-items: center; gap: 6px; }}
  .method {{ font-family: Consolas, monospace; font-weight: 700; font-size: 9.5px; padding: 2px 6px; border-radius: 4px; }}
  .ep-path {{ font-size: 10.5px; font-weight: 700; background: #f8fafc; padding: 2px 6px; }}
  .pill {{ font-size: 8.8px; font-weight: 700; padding: 2px 7px; border-radius: 999px; }}
  .pill-read {{ background: #e0f2fe; color: #0369a1; }}
  .pill-write {{ background: #fef3c7; color: #92400e; }}
  .ep-desc {{ color: #334155; font-weight: 500; margin-bottom: 5px; }}

  .code-grid {{ display: grid; grid-template-columns: 1fr; gap: 8px; margin-top: 5px; }}
  .code-grid.two-col {{ grid-template-columns: 1fr 1fr; }}
  .code-title {{ font-size: 9px; font-weight: 700; color: #475569; text-transform: uppercase; letter-spacing: 0.3px; }}
  .empty-res {{ font-size: 9.5px; color: #475569; margin-top: 4px; }}

  .enum-grid {{ display: grid; grid-template-columns: 1fr 1fr; gap: 8px; page-break-inside: avoid; }}
  .enum-card {{ border: 1px solid #e2e8f0; border-radius: 6px; padding: 7px 9px; background: #f8fafc; }}
  .enum-name {{ font-weight: 700; font-size: 9.5px; color: #0f766e; margin-bottom: 4px; }}
  .enum-vals {{ display: flex; flex-wrap: wrap; gap: 4px; }}
  .chip {{ font-family: Consolas, monospace; font-size: 8.5px; background: #ffffff; border: 1px solid #cbd5e1; padding: 1px 5px; border-radius: 4px; }}
</style>
</head>
<body>
  <div class="hero">
    <h1>{esc(spec['title'])}</h1>
    <p>{esc(spec['subtitle'])}</p>
    <div class="hero-pills">
      <span>Version v{esc(spec['version'])}</span>
      <span>Updated {esc(spec['lastUpdated'])}</span>
      <span>Base URL: {esc(spec['baseUrl'])}</span>
      <span>Modules: {len(spec.get('modules', []))}</span>
      <span>Endpoints: {total_eps}</span>
    </div>
  </div>

  <div class="quickstart">
    <div class="qs-card">
      <h4>1. Headers (Send on every call)</h4>
      <p>Use the access token returned by <code>POST /api/auth/login</code>:</p>
      <pre><code>{esc(spec['authHeader'])}
Content-Type: application/json</code></pre>
    </div>
    <div class="qs-card">
      <h4>2. Standard Error Format</h4>
      <p>Validation (400), Forbidden (403), Not Found (404), Conflict (409):</p>
      <pre><code>{fmt_json(spec['errorFormat'])}</code></pre>
    </div>
  </div>

  <h3 class="group-title">Updates Log</h3>
  <table class="mini-table">
    <thead><tr><th>Ver</th><th>Date</th><th>Branch</th><th>Module</th><th>Summary</th></tr></thead>
    <tbody>{changelog_rows}</tbody>
  </table>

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
        "--print-to-pdf-no-header",
        f"--print-to-pdf={PDF_OUTPUT}",
        HTML_OUTPUT.as_uri(),
    ]
    res = subprocess.run(cmd, capture_output=True, text=True)
    if res.returncode != 0 or not PDF_OUTPUT.exists():
        print("PDF generation failed:", res.stderr, file=sys.stderr)
        sys.exit(1)
    print(f"Generated clean PDF: {PDF_OUTPUT} ({PDF_OUTPUT.stat().st_size:,} bytes)")


if __name__ == "__main__":
    main()
