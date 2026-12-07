"""Local sandbox/bridge demonstration, not an official MCP Apps host implementation."""
from pathlib import Path
from playwright.sync_api import sync_playwright, expect

html=Path("src/test/resources/report.html").read_text()
with sync_playwright() as p:
    browser=p.chromium.launch()
    page=browser.new_page()
    page.set_content("""<div id="secret">parent-only</div><iframe sandbox="allow-scripts" id="app"></iframe>
    <script>
    window.accepted=0;window.rejected=0;
    window.addEventListener('message',e=>{
      const frame=document.getElementById('app');
      if(e.source!==frame.contentWindow||e.origin!=='null'){window.rejected++;return;}
      const d=e.data;
      if(d.jsonrpc!=='2.0'||d.method!=='tools/call'||d.params?.name!=='report'
        ||JSON.stringify(d.params.arguments)!=='{}'){window.rejected++;e.source.postMessage({id:d.id,error:{message:'denied'}},'*');return;}
      window.accepted++;e.source.postMessage({id:d.id,result:{text:'report ready'}},'*');
    });
    </script>""")
    page.locator("#app").evaluate("(f,html)=>{f.srcdoc=html}",html)
    frame=page.frame_locator("#app")
    frame.locator("#sort").click()
    assert frame.locator("#rows td").all_text_contents()==["Alpha","Zulu"]
    frame.locator("#refresh").click()
    expect(frame.locator("#result")).to_have_text("report ready")
    frame.locator("#denied").click()
    expect(frame.locator("#result")).to_have_text("denied")
    assert page.evaluate("window.accepted")==1
    assert frame.locator("body").evaluate("()=>{try{parent.document.getElementById('secret');return false}catch(e){return e.name==='SecurityError'}}")
    assert frame.locator("body").evaluate("async()=>{try{await fetch('https://example.invalid/');return false}catch(e){return true}}")
    page.evaluate("window.postMessage({jsonrpc:'2.0',id:3,method:'tools/call',params:{name:'report',arguments:{}}},'*')")
    page.wait_for_function("window.rejected===2")
    assert page.evaluate("window.accepted")==1
    browser.close()
    print("MCP_APP_SANDBOX_PASS")
