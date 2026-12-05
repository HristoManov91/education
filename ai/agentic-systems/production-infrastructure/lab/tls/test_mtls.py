"""Actual local TLS handshake with generated synthetic CA and URI SAN identities.
Not SPIRE, not the gateway, no persisted private keys."""
import http.server
import pathlib
import ssl
import subprocess
import tempfile
import threading
import unittest
import urllib.request
import urllib.error

IDENTITY="spiffe://lab.example/ns/aig/sa/reader"

class IdentityHandler(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        san=self.connection.getpeercert().get("subjectAltName", ())
        ok=[value for kind,value in san if kind=="URI"]==[IDENTITY]
        self.send_response(200 if ok else 403)
        self.end_headers()
        self.wfile.write(b"fixture" if ok else b"denied")
    def log_message(self,*args): pass

class MutualTlsTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tmp=tempfile.TemporaryDirectory()
        cls.addClassCleanup(cls.tmp.cleanup)
        cls.root=pathlib.Path(cls.tmp.name)
        def run(*args):
            subprocess.run(["openssl",*args],cwd=cls.root,check=True,stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL,timeout=20)
        for ca in ("ca","rogue"):
            run("req","-x509","-newkey","rsa:2048","-nodes","-days","1","-subj",f"/CN={ca}",
                "-keyout",f"{ca}.key","-out",f"{ca}.pem","-addext","basicConstraints=critical,CA:TRUE",
                "-addext","keyUsage=critical,keyCertSign,cRLSign","-addext","subjectKeyIdentifier=hash")
        for name,ca,ext in (
            ("server","ca","subjectAltName=DNS:localhost\nextendedKeyUsage=serverAuth"),
            ("reader","ca",f"subjectAltName=URI:{IDENTITY}\nextendedKeyUsage=clientAuth"),
            ("wrong","ca","subjectAltName=URI:spiffe://lab.example/ns/aig/sa/other\nextendedKeyUsage=clientAuth"),
            ("untrusted","rogue",f"subjectAltName=URI:{IDENTITY}\nextendedKeyUsage=clientAuth")):
            run("req","-new","-newkey","rsa:2048","-nodes","-subj",f"/CN={name}","-keyout",f"{name}.key","-out",f"{name}.csr")
            (cls.root/f"{name}.ext").write_text(ext+"\n"+"basicConstraints=critical,CA:FALSE\n"
                +"keyUsage=critical,digitalSignature,keyEncipherment\nsubjectKeyIdentifier=hash\nauthorityKeyIdentifier=keyid,issuer\n")
            run("x509","-req","-in",f"{name}.csr","-CA",f"{ca}.pem","-CAkey",f"{ca}.key","-CAcreateserial",
                "-days","1","-extfile",f"{name}.ext","-out",f"{name}.pem")
        ctx=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
        ctx.minimum_version=ssl.TLSVersion.TLSv1_2
        ctx.load_cert_chain(cls.root/"server.pem",cls.root/"server.key")
        ctx.load_verify_locations(cls.root/"ca.pem")
        ctx.verify_mode=ssl.CERT_REQUIRED
        cls.server=http.server.ThreadingHTTPServer(("127.0.0.1",0),IdentityHandler)
        cls.server.socket=ctx.wrap_socket(cls.server.socket,server_side=True)
        cls.thread=threading.Thread(target=cls.server.serve_forever,daemon=True)
        cls.thread.start()
        cls.addClassCleanup(cls.stop)
    @classmethod
    def stop(cls):
        cls.server.shutdown();cls.server.server_close();cls.thread.join(timeout=3)
    def get(self,identity=None,host="localhost"):
        ctx=ssl.create_default_context(cafile=str(self.root/"ca.pem"))
        ctx.minimum_version=ssl.TLSVersion.TLSv1_2
        if identity:
            ctx.load_cert_chain(self.root/f"{identity}.pem",self.root/f"{identity}.key")
        return urllib.request.urlopen(f"https://{host}:{self.server.server_port}/",context=ctx,timeout=5)
    def test_allowed_client_and_expected_hostname(self):
        with self.get("reader") as response:
            self.assertEqual(200,response.status);self.assertEqual(b"fixture",response.read())
    def test_trusted_wrong_uri_denied_at_application(self):
        with self.assertRaises(urllib.error.HTTPError) as error: self.get("wrong")
        self.assertEqual(403,error.exception.code)
    def test_missing_client_certificate_rejected(self):
        with self.assertRaises((ssl.SSLError,urllib.error.URLError,ConnectionError)): self.get()
    def test_untrusted_ca_rejected(self):
        with self.assertRaises((ssl.SSLError,urllib.error.URLError,ConnectionError)): self.get("untrusted")
    def test_wrong_server_hostname_rejected(self):
        with self.assertRaises(urllib.error.URLError): self.get("reader",host="127.0.0.1")
