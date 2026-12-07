import json
import os
import threading
import unittest
import uuid
from concurrent.futures import ThreadPoolExecutor
from urllib.request import Request,urlopen
from urllib.error import HTTPError
from extensions_lab import *

class ExtensionTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.store=TaskStore(os.environ["PG_DSN"])
        cls.catalog=check_extracted(os.environ["SKILL_JAR"],os.environ["EXTRACTED"],
                  "skills-provider/skills/report-review")
    def setUp(self):
        self.servers=[]
        self.a=self.server(self.store)
        self.b=self.server(TaskStore(os.environ["PG_DSN"]))
    def tearDown(self):
        for s in self.servers:
            s.shutdown();s.server_close()
    def server(self,store):
        s=ThreadingHTTPServer(("127.0.0.1",0),handler(store,self.catalog))
        threading.Thread(target=s.serve_forever,daemon=True).start();self.servers.append(s)
        return s
    def call(self,s,method,p=None,actor="alice",ext=True,ok=True):
        p=dict(p or {})
        p["_meta"]={"io.modelcontextprotocol/protocolVersion":REV,
            "io.modelcontextprotocol/clientCapabilities":{"extensions":{TASKS:{},SKILLS:{}} if ext else {}}}
        headers={"Content-Type":"application/json","Authorization":"Bearer "+actor,
                 "Mcp-Method":method,"Mcp-Protocol-Version":REV}
        for key in ["name","taskId","uri"]:
            if key in p: headers["Mcp-Name"]=p[key];break
        request=Request(f"http://127.0.0.1:{s.server_port}/mcp",data=json.dumps(
            {"jsonrpc":"2.0","id":1,"method":method,"params":p}).encode(),headers=headers)
        try:
            with urlopen(request,timeout=10) as r: body=json.load(r)
        except HTTPError as e:
            body=json.load(e)
            if ok: self.fail(body)
            return body["error"]
        self.assertTrue(ok,body)
        self.assertEqual(1,body["id"])
        return body["result"]
    def create(self,operation=None):
        return self.call(self.a,"tools/call",{"name":"make_report","arguments":{"operation":operation or str(uuid.uuid4())}})
    def test_persistence_owner_and_duplicate_creation(self):
        operation=str(uuid.uuid4());first=self.create(operation);ident=first["taskId"]
        self.assertEqual("task",first["resultType"])
        self.assertEqual(ident,self.create(operation)["taskId"])
        self.a.shutdown();self.a.server_close();self.servers.remove(self.a)
        self.assertEqual("working",self.call(self.b,"tasks/get",{"taskId":ident})["status"])
        self.call(self.b,"tasks/get",{"taskId":ident},actor="bob",ok=False)
        self.store.transition("alice",ident,"worker")
        self.assertEqual("input_required",self.call(self.b,"tasks/get",{"taskId":ident})["status"])
        self.call(self.b,"tasks/update",{"taskId":ident,"inputResponses":{"confirm":{"action":"accept","content":{"approved":True}}}})
        task=self.call(self.b,"tasks/get",{"taskId":ident})
        self.assertEqual("completed",task["status"]);self.assertFalse(task["result"]["isError"])
        self.call(self.b,"tasks/update",{"taskId":ident,"inputResponses":{}},ok=False)
    def test_declined_is_completed_and_worker_failure_is_failed(self):
        a=self.create()["taskId"];self.store.transition("alice",a,"worker")
        self.call(self.b,"tasks/update",{"taskId":a,"inputResponses":{"confirm":{"action":"decline"}}})
        task=self.call(self.b,"tasks/get",{"taskId":a})
        self.assertEqual("completed",task["status"]);self.assertTrue(task["result"]["isError"])
        b=self.create()["taskId"];self.store.transition("alice",b,"fail")
        failed=self.call(self.b,"tasks/get",{"taskId":b})
        self.assertEqual("failed",failed["status"]);self.assertEqual(-32603,failed["error"]["code"])
    def test_cancel_race_and_capability(self):
        self.assertEqual(-32021,self.call(self.a,"tools/call",{"name":"make_report","arguments":{"operation":"not-negotiated"}},ext=False,ok=False)["code"])
        ident=self.create()["taskId"];self.store.transition("alice",ident,"worker")
        def update():
            try: self.store.transition("alice",ident,"update",{"confirm":{"action":"accept","content":{"approved":True}}})
            except ValueError: pass
        with ThreadPoolExecutor(2) as pool:
            one=pool.submit(update);two=pool.submit(self.store.transition,"alice",ident,"cancel");one.result();two.result()
        task=self.call(self.b,"tasks/get",{"taskId":ident})
        self.assertIn(task["status"],["completed","cancelled"])
        self.call(self.b,"tasks/cancel",{"taskId":ident})
        self.assertEqual(task["status"],self.call(self.b,"tasks/get",{"taskId":ident})["status"])
    def test_skill_wire_and_manifest(self):
        self.call(self.a,"skills/list",ext=False,ok=False)
        listed=self.call(self.a,"skills/list")["skills"][0]
        self.assertEqual(self.catalog.frontmatter,listed["frontmatter"])
        skill=self.call(self.b,"skills/get",{"uri":listed["uri"]})["skill"]
        self.assertEqual(listed,skill)
        for entry in skill["resources"]:
            data=self.call(self.a,"resources/read",{"uri":entry["uri"]})["contents"][0]["text"].encode()
            fm=listed["frontmatter"] if entry["uri"].endswith("/SKILL.md") else None
            approved=next(x for x in listed["resources"] if x["uri"]==entry["uri"])
            self.catalog.verify(approved,entry,data,fm)
            with self.assertRaises(ValueError): self.catalog.verify(entry,entry,data+b"changed",fm)
            if fm:
                with self.assertRaises(ValueError): self.catalog.verify(entry,entry,data,{**fm,"name":"different"})
        self.call(self.a,"resources/read",{"uri":self.catalog.root+"/unapproved.md"},ok=False)
        self.call(self.a,"skills/get",{"uri":"skill://unapproved"},ok=False)

if __name__=="__main__":unittest.main()
