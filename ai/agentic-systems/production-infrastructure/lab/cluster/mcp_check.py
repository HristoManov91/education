"""Independent MCP 2026-07-28 wire subset against agentgateway v1.7.0.
Modern discovery is stateless; the routing headers must match the JSON body.
Privileged local port-forward is not an L4 isolation test.
"""
import json
import sys
import urllib.request
import urllib.error

URL=sys.argv[1]
VERSION="2026-07-28"
META={
    "io.modelcontextprotocol/protocolVersion":VERSION,
    "io.modelcontextprotocol/clientInfo":{"name":"aig-wire","version":"1"},
    "io.modelcontextprotocol/clientCapabilities":{},
}

def rpc(method,params,id,*,name_header=None,expected_http=200):
    params={**params,"_meta":META}
    message={"jsonrpc":"2.0","method":method,"params":params,"id":id}
    headers={"Content-Type":"application/json","Accept":"application/json, text/event-stream",
             "Mcp-Protocol-Version":VERSION,"Mcp-Method":method}
    if "name" in params: headers["Mcp-Name"]=name_header if name_header is not None else params["name"]
    req=urllib.request.Request(URL,data=json.dumps(message).encode(),headers=headers,method="POST")
    try:
        response=urllib.request.urlopen(req,timeout=15)
    except urllib.error.HTTPError as error:
        if expected_http!=200:
            assert error.code==expected_http,(error.code,error.read().decode())
            return {}
        if method=="tools/call" and params.get("name")=="writeFixture" and error.code==403:
            return {"error":{"code":403}}
        raise
    with response:
        assert response.status==expected_http,response.status
        assert response.headers.get("Mcp-Session-Id") is None,"Unexpected legacy session"
        if "text/event-stream" in response.headers.get("Content-Type",""):
            for line in response:
                if line.startswith(b"data:"):
                    result=json.loads(line[5:])
                    if result.get("id")==id:return result
            raise AssertionError("No matching SSE response")
        result=json.load(response)
        assert result.get("id")==id,result
        return result

discover=rpc("server/discover",{},1)
assert "result" in discover,discover
listed=rpc("tools/list",{},2)["result"]["tools"]
assert {tool["name"] for tool in listed}=={"readFixture"},listed
read=rpc("tools/call",{"name":"readFixture","arguments":{}},3)
assert "error" not in read and not read["result"].get("isError",False) and "42" in json.dumps(read["result"]),read
denied=rpc("tools/call",{"name":"writeFixture","arguments":{}},4)
assert ("error" in denied and denied["error"]["code"] in (-32602,403)) or denied.get("result",{}).get("isError") is True,denied
rpc("tools/call",{"name":"writeFixture","arguments":{}},5,name_header="readFixture",expected_http=400)
print("MCP_DISCOVER_LIST_READ_DIRECT_DENY_HEADER_MISMATCH_PASS")
