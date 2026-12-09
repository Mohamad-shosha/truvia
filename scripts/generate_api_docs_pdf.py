"""
TRUVIA (NextRisk AI) — Executive Frontend API Integration PDF Generator
Reads docs/api-docs/grc_api_spec.json, renders a clean, refined HTML guide,
and compiles docs/TRUVIA_GRC_API_Documentation.pdf via Headless Chrome with
--no-pdf-header-footer (no file:/// URLs) and a clean "Mohamed Shosha" footer.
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
        badge = '<span class="req">Required</span>' if p.get("required") else '<span class="opt">Optional</span>'
        rows.append(
            f"<tr><td><code>{esc(p['name'])}</code></td>"
            f"<td>{esc(p['in'])}</td>"
            f"<td><code>{esc(p['type'])}</code></td>"
            f"<td>{badge}</td>"
            f"<td>{esc(p['desc'])}</td></tr>"
        )
    return (
        '<table class="mini-table"><thead><tr>'
        '<th style="width:24%">Parameter</th><th style="width:9%">In</th>'
        '<th style="width:17%">Type</th><th style="width:11%">Status</th><th>Description</th>'
        f'</tr></thead><tbody>{"".join(rows)}</tbody></table>'
    )


def render_endpoint(ep: dict) -> str:
    has_req = ep.get("requestBody") is not None
    has_res = ep.get("responseBody") is not None

    blocks = []
    if has_req:
        blocks.append(
            '<div class="code-box">'
            '<div class="code-title">Request Body (JSON)</div>'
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
    ep_count = sum(len(g.get("endpoints", [])) for g in mod.get("groups", []))
    clean_name = mod["name"].split(":", 1)[-1].strip() if ":" in mod["name"] else mod["name"]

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
          <h2>{esc(clean_name)}</h2>
          <p>{esc(mod['description'])}</p>
        </div>
        <div class="mod-count">{ep_count} Endpoints</div>
      </div>

      <div class="rbac-strip">
        <div><strong>Read Access:</strong> {esc(mod['rbac']['read'])}</div>
        <div><strong>Write Access:</strong> {esc(mod['rbac']['write'])}</div>
      </div>

      <h3 class="group-title">Quick Screen-to-API Map</h3>
      <table class="mini-table">
        <thead><tr><th>UI Screen / Action</th><th style="width:18%">Method</th><th style="width:32%">Endpoint</th></tr></thead>
        <tbody>{ui_rows}</tbody>
      </table>

      {"".join(groups_html)}

      <h3 class="group-title">Dropdown &amp; Enum Values</h3>
      <div class="enum-grid">{enum_cards}</div>
    </section>
    """


def build_html(spec: dict) -> str:
    total_eps = sum(
        len(g.get("endpoints", []))
        for m in spec.get("modules", [])
        for g in m.get("groups", [])
    )
    changelog_rows = "".join(
        f"<tr><td><strong>v{esc(c['version'])}</strong></td><td>{esc(c['date'])}</td>"
        f"<td><strong>{esc(c['module'])}</strong></td><td>{esc(c['summary'])}</td></tr>"
        for c in spec.get("changelog", [])
    )
    modules_html = "".join(render_module(m) for m in spec.get("modules", []))

    return f"""<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8" />
<title>{esc(spec['title'])}</title>
<style>
  @page {{
    size: A4;
    margin: 14mm 13mm 18mm 13mm;
    @bottom-center {{
      content: "Mohamed Shosha";
      font-family: 'Segoe UI', Arial, sans-serif;
      font-size: 9pt;
      font-weight: 600;
      color: #64748b;
      letter-spacing: 0.4px;
    }}
  }}
  * {{ box-sizing: border-box; }}
  body {{
    font-family: 'Segoe UI', -apple-system, BlinkMacSystemFont, Roboto, Arial, sans-serif;
    color: #1e293b;
    background: #ffffff;
    margin: 0;
    font-size: 11px;
    line-height: 1.52;
  }}

  .hero {{
    background: linear-gradient(135deg, #064e3b 0%, #0f766e 65%, #14b8a6 100%);
    color: #ffffff;
    padding: 26px 30px;
    border-radius: 14px;
    margin-bottom: 20px;
    position: relative;
  }}
  .hero-brand {{
    font-size: 10px;
    font-weight: 700;
    letter-spacing: 2px;
    text-transform: uppercase;
    opacity: 0.85;
    margin-bottom: 6px;
  }}
  .hero h1 {{ margin: 0 0 6px; font-size: 22px; font-weight: 700; letter-spacing: -0.3px; }}
  .hero p {{ margin: 0 0 16px; opacity: 0.92; font-size: 12px; }}
  .hero-pills {{ display: flex; flex-wrap: wrap; gap: 8px; font-size: 10px; }}
  .hero-pills span {{
    background: rgba(255,255,255,0.18);
    border: 1px solid rgba(255,255,255,0.22);
    padding: 4px 12px;
    border-radius: 999px;
    font-weight: 500;
  }}

  .quickstart {{ display: grid; grid-template-columns: 1fr 1fr; gap: 14px; margin-bottom: 20px; }}
  .qs-card {{
    background: #f8fafc;
    border: 1px solid #e2e8f0;
    border-top: 3px solid #0d9488;
    border-radius: 10px;
    padding: 13px 15px;
  }}
  .qs-card h4 {{ margin: 0 0 6px; font-size: 11px; color: #0f766e; text-transform: uppercase; letter-spacing: 0.5px; }}
  .qs-card p {{ margin: 0 0 8px; color: #475569; font-size: 10.5px; }}

  code {{
    font-family: Consolas, 'Cascadia Code', monospace;
    font-size: 9.6px;
    background: #f1f5f9;
    padding: 1.5px 5px;
    border-radius: 4px;
    color: #0f172a;
  }}
  pre {{
    background: #f8fafc;
    color: #0f172a;
    border: 1px solid #e2e8f0;
    padding: 10px 12px;
    border-radius: 8px;
    margin: 5px 0 0;
    font-size: 9.2px;
    line-height: 1.44;
    white-space: pre-wrap;
    word-break: break-word;
  }}
  pre code {{ background: transparent; color: inherit; padding: 0; font-size: inherit; }}

  .mod-header {{
    display: flex; justify-content: space-between; align-items: center; gap: 14px;
    background: linear-gradient(90deg, #ecfdf5 0%, #f0fdfa 100%);
    border: 1px solid #a7f3d0;
    border-left: 5px solid #059669;
    padding: 14px 18px;
    border-radius: 10px;
    margin: 22px 0 12px;
    break-after: avoid;
  }}
  .mod-header h2 {{ margin: 0 0 4px; font-size: 16.5px; color: #064e3b; }}
  .mod-header p {{ margin: 0; color: #334155; font-size: 10.8px; }}
  .mod-count {{
    background: #065f46; color: #ffffff; font-weight: 700; font-size: 10px;
    padding: 5px 13px; border-radius: 999px; white-space: nowrap;
  }}

  .rbac-strip {{
    display: flex; flex-direction: column; gap: 4px;
    background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 8px;
    padding: 10px 14px; font-size: 10px; color: #334155;
  }}

  .group-title {{
    margin: 20px 0 9px; font-size: 13px; color: #0f172a; font-weight: 700;
    border-bottom: 2px solid #e2e8f0; padding-bottom: 5px;
    break-after: avoid;
  }}

  .mini-table {{ width: 100%; border-collapse: collapse; margin: 6px 0 12px; font-size: 10px; }}
  .mini-table th, .mini-table td {{ border: 1px solid #e2e8f0; padding: 6.5px 9px; text-align: left; vertical-align: top; }}
  .mini-table th {{ background: #f1f5f9; font-weight: 700; color: #334155; }}
  .mini-table tbody tr:nth-child(even) {{ background: #fafcff; }}
  .req {{ color: #b91c1c; font-weight: 700; font-size: 9px; }}
  .opt {{ color: #64748b; font-size: 9px; }}

  .ep-card {{
    border: 1px solid #cbd5e1;
    border-radius: 10px;
    padding: 13px 15px;
    margin-bottom: 13px;
    background: #ffffff;
    break-inside: avoid;
  }}
  .ep-top {{ display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px; }}
  .ep-route {{ display: flex; align-items: center; gap: 8px; }}
  .method {{ font-family: Consolas, monospace; font-weight: 700; font-size: 10px; padding: 3px 8px; border-radius: 5px; }}
  .ep-path {{ font-size: 11px; font-weight: 700; background: #f1f5f9; padding: 3px 8px; }}
  .pill {{ font-size: 9px; font-weight: 700; padding: 3px 10px; border-radius: 999px; }}
  .pill-read {{ background: #e0f2fe; color: #0369a1; }}
  .pill-write {{ background: #fef3c7; color: #92400e; }}
  .ep-desc {{ color: #334155; font-weight: 500; margin-bottom: 7px; font-size: 10.8px; }}

  .code-grid {{ display: grid; grid-template-columns: 1fr; gap: 10px; margin-top: 7px; }}
  .code-grid.two-col {{ grid-template-columns: 1fr 1fr; }}
  .code-title {{ font-size: 9.2px; font-weight: 700; color: #0f766e; text-transform: uppercase; letter-spacing: 0.4px; }}
  .empty-res {{ font-size: 10px; color: #475569; margin-top: 5px; }}

  .enum-grid {{ display: grid; grid-template-columns: 1fr 1fr; gap: 10px; break-inside: avoid; }}
  .enum-card {{ border: 1px solid #e2e8f0; border-radius: 8px; padding: 10px 12px; background: #f8fafc; }}
  .enum-name {{ font-weight: 700; font-size: 10px; color: #0f766e; margin-bottom: 5px; }}
  .enum-vals {{ display: flex; flex-wrap: wrap; gap: 5px; }}
  .chip {{ font-family: Consolas, monospace; font-size: 9px; background: #ffffff; border: 1px solid #cbd5e1; padding: 2px 6px; border-radius: 4px; }}

  .doc-signoff {{
    margin-top: 26px;
    padding-top: 12px;
    border-top: 1px solid #e2e8f0;
    text-align: center;
    font-size: 10.5px;
    font-weight: 600;
    color: #64748b;
    letter-spacing: 0.4px;
  }}
</style>
</head>
<body>
  <div class="hero">
    <div class="hero-brand">TRUVIA · GRC PLATFORM</div>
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
      <h4>1. Request Headers</h4>
      <p>Attach the token from <code>POST /api/auth/login</code> on every request:</p>
      <pre><code>{esc(spec['authHeader'])}
Content-Type: application/json</code></pre>
    </div>
    <div class="qs-card">
      <h4>2. Standard Error Response</h4>
      <p>Returned on 400 (Validation), 403 (Forbidden), 404 (Not Found), 409 (Conflict):</p>
      <pre><code>{fmt_json(spec['errorFormat'])}</code></pre>
    </div>
  </div>

  <h3 class="group-title">What's Included</h3>
  <table class="mini-table">
    <thead><tr><th style="width:10%">Ver</th><th style="width:14%">Date</th><th style="width:26%">Module</th><th>Summary</th></tr></thead>
    <tbody>{changelog_rows}</tbody>
  </table>

  {modules_html}

  <div class="doc-signoff">Mohamed Shosha</div>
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
        f"--print-to-pdf={PDF_OUTPUT}",
        HTML_OUTPUT.as_uri(),
    ]
    res = subprocess.run(cmd, capture_output=True, text=True)
    if res.returncode != 0 or not PDF_OUTPUT.exists():
        print("PDF generation failed:", res.stderr, file=sys.stderr)
        sys.exit(1)
    print(f"Generated polished PDF: {PDF_OUTPUT} ({PDF_OUTPUT.stat().st_size:,} bytes)")


if __name__ == "__main__":
    main()
