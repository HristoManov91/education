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
        if expected_http==200:
            raise
        with error:
            body=error.read()
            assert error.code==expected_http,(error.code,body)
            assert error.headers.get_content_type()=="application/json",body
            result=json.loads(body)
            assert result.get("jsonrpc")=="2.0" and result.get("id")==id,result
            assert "error" in result and "result" not in result,result
            return result
    with response:
        assert expected_http==200 and response.status==200,response.status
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
# Pinned gateway masks denied tools as unknown resources (HTTP 400 / INVALID_PARAMS).
# Do not treat just any 400 as authorization evidence.
denied=rpc("tools/call",{"name":"writeFixture","arguments":{}},4,expected_http=400)
assert denied["error"]["code"]==-32602 and denied["error"]["message"]=="unknown resource",denied
mismatch=rpc("tools/call",{"name":"writeFixture","arguments":{}},5,name_header="readFixture",expected_http=400)
assert mismatch["error"]["code"]!=-32602,mismatch
assert "mcp-name header/body mismatch" in mismatch["error"]["message"].lower(),mismatch
print("MCP_AUTHORIZATION_DENY_HTTP400_JSONRPC_INVALID_PARAMS_PASS")
print("MCP_HEADER_BODY_MISMATCH_PASS")
print("MCP_DISCOVER_LIST_READ_DIRECT_DENY_HEADER_MISMATCH_PASS")
