import unittest
from cimd_policy import *

class CimdPolicyTest(unittest.TestCase):
    def setUp(self):
        self.url = "https://clients.example.test/report.json"
        self.redirect = "http://127.0.0.1:8085/callback"
        self.doc = {"client_id": self.url, "redirect_uris": [self.redirect]}

    def check(self, **kw):
        args = dict(client_id=self.url, fetched_url=self.url, document=self.doc,
                    redirect=self.redirect, resolved_ips=["8.8.8.8"])
        args.update(kw)
        return verify_document(**args)

    def test_registration_order(self):
        self.assertEqual("registered", choose_registration(True, True, True))
        self.assertEqual("cimd", choose_registration(False, True, True))
        self.assertEqual("dcr", choose_registration(False, False, True))
        self.assertEqual("manual", choose_registration(False, False, False))

    def test_exact_identity_and_redirect(self):
        self.assertEqual(self.doc, self.check())
        for kw in [dict(document={**self.doc, "client_id": self.url+"/"}),
                   dict(redirect=self.redirect+"/"), dict(fetched_url=self.url+"/"),
                   dict(status=302), dict(content_type="text/html")]:
            with self.subTest(kw=kw), self.assertRaises(ValueError):
                self.check(**kw)

    def test_untrusted_network(self):
        for addr in ["127.0.0.1", "::1", "169.254.169.254", "10.0.0.1", "192.168.1.1", "0.0.0.0"]:
            with self.subTest(addr=addr), self.assertRaises(ValueError):
                self.check(resolved_ips=["8.8.8.8",addr])
        for url in ["http://clients.example.test/report.json", "https://evil.example/report.json",
                    "https://u@clients.example.test/report.json",self.url+"#fragment"]:
            with self.subTest(url=url), self.assertRaises(ValueError):
                self.check(client_id=url)

    def test_issuer_state_and_error(self):
        issuer = "https://as.example.test"
        ok = {"iss":issuer,"state":"nonce","code":"one"}
        self.assertEqual("one",verify_callback(issuer,True,ok,"nonce"))
        for response, flag in [({**ok,"iss":issuer+"/"}, True),
                               ({**ok,"iss":"https://other.example.test"}, False),
                               ({"state":"nonce","code":"one"},True),
                               ({**ok,"state":"wrong"},True),
                               ({**ok,"error":"denied"},True)]:
            with self.subTest(response=response), self.assertRaises(ValueError):
                verify_callback(issuer,flag,response,"nonce")

    def test_pkce_resource_and_replay(self):
        verifier = "a"*43
        record = {"used":False,"challenge":challenge(verifier),"resource":"https://mcp.example.test/mcp"}
        with self.assertRaises(ValueError): verify_exchange(record,"b"*43,record["resource"])
        with self.assertRaises(ValueError): verify_exchange(record,verifier,"https://other.example.test/mcp")
        verify_exchange(record,verifier,record["resource"])
        with self.assertRaises(ValueError): verify_exchange(record,verifier,record["resource"])

if __name__ == "__main__": unittest.main()
