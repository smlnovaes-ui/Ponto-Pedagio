import unittest, json, copy, tempfile, pathlib, tarfile, io, subprocess
from prepare_tiles import plan, unpack, LOCK
class TilesTest(unittest.TestCase):
    def setUp(self): self.lock=json.loads(LOCK.read_text())
    def test_pinned(self):
        x=plan(self.lock,["RJ","SP","RJ"])
        self.assertEqual([p["file"] for p in x],["andorinha-base.tar.zst","andorinha-RJ.tar.zst","andorinha-SP.tar.zst"])
        self.assertEqual(len(plan(self.lock,list(self.lock["states"]))),28)
    def test_reject(self):
        for k,v in [("engine","3.6.3"),("release_url","https://example.org/"),("build_id","../bad")]:
            bad=copy.deepcopy(self.lock);bad[k]=v
            with self.assertRaises(ValueError): plan(bad,["RJ"])
        with self.assertRaises(KeyError):plan(self.lock,["XX"])
    def test_archive(self):
        with tempfile.TemporaryDirectory() as d:
            p=pathlib.Path(d);dest=p/"tiles";dest.mkdir()
            for name,body,good in [("0/001/001.gph",b"tile",True),("0/001/001.gph",b"tile",True),("0/001/001.gph",b"wrong",False),("../escape.gph",b"a",False),("other.exe",b"bad",False)]:
                with tarfile.open(p/"a.tar","w") as t:
                    m=tarfile.TarInfo(name);m.size=len(body);t.addfile(m,io.BytesIO(body))
                subprocess.run(["zstd","-q","-f",str(p/"a.tar"),"-o",str(p/"a.zst")],check=True)
                if good:unpack(p/"a.zst",dest,100)
                else:
                    with self.assertRaises(ValueError):unpack(p/"a.zst",dest,100)
            self.assertEqual((dest/"0/001/001.gph").read_bytes(),b"tile")
            self.assertFalse((p/"escape.gph").exists())
if __name__=="__main__": unittest.main()
