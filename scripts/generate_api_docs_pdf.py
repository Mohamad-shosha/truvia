"""
TRUVIA (NextRisk AI) — Dynamic GRC Backend API Integration PDF Generator
Reads docs/api-docs/grc_api_spec.json, renders print-optimized HTML, and compiles
docs/TRUVIA_GRC_API_Documentation.pdf via Headless Chrome.
Re-run after every completed GRC feature branch to keep frontend integration docs live.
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


def format_json(obj) -> str:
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
        return '<p class="muted">No path or query parameters.</p>'
    rows = []
    for p in params:
        req = '<span class="req">Required</span>' if p.get("required") else '<span class="opt">Optional</span>'
        rows.append(
            f"<tr><td><code>{esc(p['name'])}</code></td>"
            f"<td>{esc(p['in'])}</td>"
            f"<td><code>{esc(p['type'])}</code></td>"
            f"<td>{req}</td>"
            f"<td>{esc(p['desc'])}</td></tr>"
        )
    return (
        '<table class="param-table"><thead><tr>'
        '<th>Parameter</th><th>In</th><th>Type</th><th>Required</th><th>Description</th>'
        f'</tr></thead><tbody>{"".join(rows)}</tbody></table>'
    )


def render_endpoint(ep: dict) -> str:
    req_block = ""
    if ep.get("requestBody") is not None:
        req_block = (
            '<div class="code-col">'
            '<div class="code-label">Request Body (application/json)</div>'
            f'<pre><code>{format_json(ep["requestBody"])}</code></pre>'
            '</div>'
        )
    res_block = ""
    if ep.get("responseBody") is not None:
        res_block = (
            '<div class="code-col">'
            f'<div class="code-label">Response ({esc(ep["responseStatus"])})</div>'
            f'<pre><code>{format_json(ep["responseBody"])}</code></pre>'
            '</div>'
        )
    else:
        res_block = f'<p class="muted"><strong>Response:</strong> {esc(ep["responseStatus"])} (empty body)</p>'

    bodies = f'<div class="code-grid">{req_block}{res_block}</div>' if (req_block or ep.get("responseBody") is not None) else res_block

    return f"""
    <div class="endpoint-card">
      <div class="endpoint-head">
        <div class="endpoint-route">
          {method_badge(ep['method'])}
          <code class="path">{esc(ep['path'])}</code>
        </div>
        <span class="access-badge access-{esc(ep['access']).lower()}">{esc(ep['access'])}</span>
      </div>
      <div class="endpoint-summary">{esc(ep['summary'])}</div>
      {render_params(ep.get('params', []))}
      {bodies}
    </div>
    """


def render_module(mod: dict) -> str:
    enum_rows = "".join(
        f"<tr><td><code>{esc(k)}</code></td><td><code>{esc(', '.join(v))}</code></td></tr>"
        for k, v in mod.get("enums", {}).items()
    )
    endpoints_html = "".join(render_endpoint(ep) for ep in mod.get("endpoints", []))
    return f"""
    <section class="module-section">
      <div class="module-banner">
        <div>
          <h2>{esc(mod['name'])}</h2>
          <p class="module-desc">{esc(mod['description'])}</p>
        </div>
        <div class="module-meta">
          <div><strong>Branch:</strong> <code>{esc(mod['branch'])}</code></div>
          <div><strong>Migration:</strong> <code>{esc(mod['migration'])}</code></div>
          <div><strong>Endpoints:</strong> {len(mod.get('endpoints', []))}</div>
        </div>
      </div>

      <div class="rbac-box">
        <div><strong>READ Roles:</strong> <code>{esc(', '.join(mod['rbac']['read']))}</code></div>
        <div><strong>WRITE Roles:</strong> <code>{esc(', '.join(mod['rbac']['write']))}</code></div>
      </div>

      <h3>Enum Values Reference</h3>
      <table class="param-table">
        <thead><tr><th>Enum</th><th>Allowed Values</th></tr></thead>
        <tbody>{enum_rows}</tbody>
      </table>

      <h3>Endpoints</h3>
      {endpoints_html}
    </section>
    """


def build_html(spec: dict) -> str:
    changelog_rows = "".join(
        f"<tr><td><strong>v{esc(c['version'])}</strong></td>"
        f"<td>{esc(c['date'])}</td>"
        f"<td><code>{esc(c['branch'])}</code></td>"
        f"<td>{esc(c['module'])}</td>"
        f"<td>{esc(c['summary'])}</td></tr>"
        for c in spec.get("changelog", [])
    )
    modules_html = "".join(render_module(m) for m in spec.get("modules", []))
    total_endpoints = sum(len(m.get("endpoints", [])) for m in spec.get("modules", []))

    return f"""<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8" />
<title>{esc(spec['title'])}</title>
<style>
  @page {{ size: A4; margin: 14mm 12mm; }}
  * {{ box-sizing: border-box; }}
  body {{
    font-family: 'Segoe UI', -apple-system, BlinkMacSystemFont, Roboto, Arial, sans-serif;
    color: #0f172a;
    background: #ffffff;
    margin: 0;
    padding: 0;
    font-size: 11px;
    line-height: 1.45;
  }}
  .cover {{
    background: linear-gradient(135deg, #064e3b 0%, #0f766e 60%, #14b8a6 100%);
    color: #ffffff;
    padding: 28px 30px;
    border-radius: 12px;
    margin-bottom: 18px;
  }}
  .cover h1 {{ margin: 0 0 6px; font-size: 22px; letter-spacing: -0.3px; }}
  .cover p {{ margin: 0 0 14px; opacity: 0.92; font-size: 12.5px; }}
  .cover-meta {{ display: flex; flex-wrap: wrap; gap: 12px; font-size: 10.5px; }}
  .cover-pill {{ background: rgba(255,255,255,0.16); padding: 4px 10px; border-radius: 999px; }}
  .info-grid {{ display: grid; grid-template-columns: 1fr 1fr; gap: 12px; margin-bottom: 16px; }}
  .info-card {{ border: 1px solid #e2e8f0; border-radius: 8px; padding: 12px; background: #f8fafc; }}
  .info-card h3 {{ margin: 0 0 6px; font-size: 12px; color: #0f766e; }}
  h2 {{ margin: 0 0 4px; font-size: 16px; color: #064e3b; }}
  h3 {{ margin: 14px 0 6px; font-size: 12.5px; color: #0f172a; border-bottom: 1px solid #e2e8f0; padding-bottom: 3px; }}
  code {{ font-family: Consolas, 'Cascadia Code', monospace; font-size: 10px; background: #f1f5f9; padding: 1px 4px; border-radius: 4px; color: #0f172a; }}
  pre {{
    background: #0f172a;
    color: #e2e8f0;
    padding: 9px 11px;
    border-radius: 6px;
    overflow-x: auto;
    margin: 4px 0 0;
    font-size: 9.2px;
    line-height: 1.38;
    white-space: pre-wrap;
    word-break: break-word;
  }}
  pre code {{ background: transparent; color: inherit; padding: 0; font-size: inherit; }}
  .module-section {{ margin-top: 18px; page-break-before: auto; }}
  .module-banner {{
    display: flex; justify-content: space-between; gap: 16px;
    background: #ecfdf5; border: 1px solid #a7f3d0; border-left: 4px solid #059669;
    padding: 12px 14px; border-radius: 8px; margin-bottom: 10px;
  }}
  .module-desc {{ margin: 4px 0 0; color: #334155; }}
  .module-meta {{ font-size: 10px; white-space: nowrap; text-align: right; color: #065f46; }}
  .rbac-box {{
    background: #f8fafc; border: 1px solid #cbd5e1; border-radius: 6px;
    padding: 8px 12px; font-size: 10px; display: flex; flex-direction: column; gap: 4px;
  }}
  .param-table {{ width: 100%; border-collapse: collapse; margin: 6px 0 10px; font-size: 10px; }}
  .param-table th, .param-table td {{ border: 1px solid #e2e8f0; padding: 5px 7px; text-align: left; vertical-align: top; }}
  .param-table th {{ background: #f1f5f9; font-weight: 600; color: #334155; }}
  .req {{ color: #b91c1c; font-weight: 600; }}
  .opt {{ color: #64748b; }}
  .endpoint-card {{
    border: 1px solid #cbd5e1;
    border-radius: 8px;
    padding: 10px 12px;
    margin-bottom: 12px;
    background: #ffffff;
    page-break-inside: avoid;
  }}
  .endpoint-head {{ display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px; }}
  .endpoint-route {{ display: flex; align-items: center; gap: 8px; }}
  .method {{ font-weight: 700; font-size: 10px; padding: 2px 7px; border-radius: 4px; font-family: Consolas, monospace; }}
  .path {{ font-size: 11px; font-weight: 600; background: #f8fafc; padding: 2px 6px; }}
  .access-badge {{ font-size: 9.5px; font-weight: 700; padding: 2px 7px; border-radius: 999px; }}
  .access-read {{ background: #e0f2fe; color: #0369a1; }}
  .access-write {{ background: #fef3c7; color: #92400e; }}
  .endpoint-summary {{ font-weight: 600; color: #1e293b; margin-bottom: 6px; }}
  .code-grid {{ display: grid; grid-template-columns: 1fr; gap: 8px; margin-top: 6px; }}
  .code-label {{ font-size: 9.5px; font-weight: 700; color: #475569; text-transform: uppercase; letter-spacing: 0.4px; }}
  .muted {{ color: #64748b; margin: 4px 0; font-size: 10px; }}
</style>
</head>
<body>
  <div class="cover">
    <h1>{esc(spec['title'])}</h1>
    <p>{esc(spec['subtitle'])}</p>
    <div class="cover-meta">
      <span class="cover-pill">Version: v{esc(spec['version'])}</span>
      <span class="cover-pill">Updated: {esc(spec['lastUpdated'])}</span>
      <span class="cover-pill">Base URL: {esc(spec['baseUrl'])}</span>
      <span class="cover-pill">Documented Modules: {len(spec.get('modules', []))}</span>
      <span class="cover-pill">Total Endpoints: {total_endpoints}</span>
    </div>
  </div>

  <div class="info-grid">
    <div class="info-card">
      <h3>Authentication &amp; Headers</h3>
      <p>Every endpoint requires a valid JWT access token obtained from <code>POST /api/auth/login</code>:</p>
      <pre><code>{esc(spec['authHeader'])}
Content-Type: application/json</code></pre>
    </div>
    <div class="info-card">
      <h3>Standard Error Envelope (4xx / 5xx)</h3>
      <pre><code>{format_json(spec['errorFormat'])}</code></pre>
    </div>
  </div>

  <h3>Dynamic Changelog (Per Completed Feature Branch)</h3>
  <table class="param-table">
    <thead><tr><th>Version</th><th>Date</th><th>Branch</th><th>Module</th><th>Changes</th></tr></thead>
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
    print(f"Wrote HTML: {HTML_OUTPUT}")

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
    print(f"Wrote PDF: {PDF_OUTPUT} ({PDF_OUTPUT.stat().st_size:,} bytes)")


if __name__ == "__main__":
    main()
