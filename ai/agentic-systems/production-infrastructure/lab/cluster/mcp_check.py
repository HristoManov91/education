"""Independent Streamable HTTP MCP subset against actual gateway (privileged local port-forward)."""
import json
import sys
import urllib.request
import urllib.error

URL=sys.argv[1]
session=None
version=None
def rpc(method,params,id=None):
    global session,version
    message={"jsonrpc":"2.0","method":method,"params":params}
    if id is not None: message["id"]=id
    headers={"Content-Type":"application/json","Accept":"application/json, text/event-stream"}
    if session: headers["Mcp-Session-Id"]=session
    if version: headers["MCP-Protocol-Version"]=version
    req=urllib.request.Request(URL,data=json.dumps(message).encode(),headers=headers,method="POST")
    try:
        response=urllib.request.urlopen(req,timeout=15)
    except urllib.error.HTTPError as error:
        if method=="tools/call" and params.get("name")=="writeFixture" and error.code==403:
            return {"error":{"code":403}}
        raise
    with response:
        session=response.headers.get("Mcp-Session-Id") or session
        if id is None:
            assert response.status in (200,202,204),response.status
            return {}
        if "text/event-stream" in response.headers.get("Content-Type",""):
            for line in response:
                if line.startswith(b"data:"):
                    result=json.loads(line[5:])
                    if result.get("id")==id:return result
            raise AssertionError("No matching SSE response")
        result=json.load(response)
        assert result.get("id")==id,result
        return result

init=rpc("initialize",{"protocolVersion":"2025-03-26","capabilities":{},"clientInfo":{"name":"aig-wire","version":"1"}},1)
version=init["result"]["protocolVersion"]
rpc("notifications/initialized",{})
listed=rpc("tools/list",{},2)["result"]["tools"]
assert {tool["name"] for tool in listed}=={"readFixture"},listed
read=rpc("tools/call",{"name":"readFixture","arguments":{}},3)
assert "error" not in read and not read["result"].get("isError",False) and "42" in json.dumps(read["result"]),read
denied=rpc("tools/call",{"name":"writeFixture","arguments":{}},4)
assert ("error" in denied and denied["error"]["code"] in (-32602,403)) or denied.get("result",{}).get("isError") is True,denied
print("MCP_LIST_READ_DIRECT_DENY_PASS")
