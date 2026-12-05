"""Independent ACP v1 STDIO subset; no SDK on the client side."""
import json
import os
import pathlib
import queue
import shutil
import subprocess
import tempfile
import threading
import time
import unittest

class WireTest(unittest.TestCase):
    def setUp(self):
        root=pathlib.Path(__file__).resolve().parent
        cp=str(root/"target/classes")+os.pathsep+(root/"target/classpath.txt").read_text().strip()
        self.workspace=tempfile.TemporaryDirectory()
        self.addCleanup(self.workspace.cleanup)
        java=shutil.which("java")
        self.stderr=tempfile.TemporaryFile()
        self.addCleanup(self.stderr.close)
        self.p=subprocess.Popen([java,"-cp",cp,"bg.hristomanov.education.bba.FixtureAgent","implementer"],
            stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=self.stderr,text=True,bufsize=1,
            cwd=self.workspace.name,env={"PATH":os.environ.get("PATH","")})
        self.addCleanup(self.stop)
        self.lines=queue.Queue()
        threading.Thread(target=lambda:[self.lines.put(line) for line in self.p.stdout],daemon=True).start()
        self.i=0
        self.send_request("initialize",{"protocolVersion":1,"clientCapabilities":{}})
        response,_=self.answer(self.i)
        self.assertEqual(1,response["result"]["protocolVersion"])

    def stop(self):
        if self.p.stdin:
            self.p.stdin.close()
        try: self.p.wait(timeout=3)
        except subprocess.TimeoutExpired:
            self.p.kill();self.p.wait(timeout=3)
        self.p.stdout.close()

    def send(self,message):
        self.p.stdin.write(json.dumps({"jsonrpc":"2.0",**message})+"\n");self.p.stdin.flush()

    def send_request(self,method,params):
        self.i+=1;self.send({"id":self.i,"method":method,"params":params});return self.i

    def recv(self,deadline):
        left=deadline-time.monotonic()
        if left<=0: self.fail("wire response timeout")
        msg=json.loads(self.lines.get(timeout=left))
        self.assertEqual("2.0",msg["jsonrpc"]);return msg

    def answer(self,id,permission=None):
        deadline=time.monotonic()+15;updates=[]
        while True:
            msg=self.recv(deadline)
            if msg.get("method")=="session/request_permission":
                self.assertIsNotNone(permission)
                options=msg["params"]["options"]
                choice=next(o["optionId"] for o in options if o["kind"]==permission)
                self.send({"id":msg["id"],"result":{"outcome":{"outcome":"selected","optionId":choice}}})
            elif "method" in msg:
                self.assertEqual("session/update",msg["method"])
                self.assertNotIn("id",msg)
                updates.append(msg["params"])
            else:
                self.assertEqual(id,msg["id"]);return msg,updates

    def session(self):
        i=self.send_request("session/new",{"cwd":self.workspace.name,"mcpServers":[]})
        return self.answer(i)[0]["result"]["sessionId"]

    def prompt(self,s,text,permission=None):
        i=self.send_request("session/prompt",{"sessionId":s,"prompt":[{"type":"text","text":text}]})
        return self.answer(i,permission)

    def test_wire_lifecycle_updates_and_response(self):
        s=self.session()
        msg,updates=self.prompt(s,"candidate")
        self.assertEqual("end_turn",msg["result"]["stopReason"])
        self.assertEqual([s],[u["sessionId"] for u in updates])
        self.assertEqual("agent_message_chunk",updates[0]["update"]["sessionUpdate"])
        self.assertEqual("proposal:41",updates[0]["update"]["content"]["text"])

    def test_wire_unknown_method_and_session(self):
        i=self.send_request("nonexistent/method",{})
        self.assertEqual(-32601,self.answer(i)[0]["error"]["code"])
        self.assertEqual(-32002,self.prompt("missing","candidate")[0]["error"]["code"])

    def test_wire_permission_denial_and_allow(self):
        s=self.session()
        self.assertEqual("refusal",self.prompt(s,"permission","reject_once")[0]["result"]["stopReason"])
        self.assertEqual("counter:0",self.prompt(s,"count")[1][0]["update"]["content"]["text"])
        self.assertEqual("end_turn",self.prompt(s,"permission","allow_once")[0]["result"]["stopReason"])
        self.assertEqual("counter:1",self.prompt(s,"count")[1][0]["update"]["content"]["text"])

    def test_wire_cancel_while_active(self):
        s=self.session()
        i=self.send_request("session/prompt",{"sessionId":s,"prompt":[{"type":"text","text":"wait"}]})
        msg=self.recv(time.monotonic()+10)
        self.assertEqual("waiting",msg["params"]["update"]["content"]["text"])
        self.send({"method":"session/cancel","params":{"sessionId":s}})
        self.assertEqual("cancelled",self.answer(i)[0]["result"]["stopReason"])
        self.assertEqual("end_turn",self.prompt(s,"count")[0]["result"]["stopReason"])
