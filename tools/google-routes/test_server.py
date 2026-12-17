import importlib.util
import io
import json
from pathlib import Path
import unittest
from unittest.mock import patch

spec = importlib.util.spec_from_file_location("routes_server", Path(__file__).with_name("server.py"))
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)


class RoutesTest(unittest.TestCase):
    def test_request_and_price(self):
        data = {"routes": [{"distanceMeters": 1000, "duration": "60s",
                            "travelAdvisory": {"tollInfo": {"estimatedPrice": [
                                {"currencyCode": "BRL", "units": "17", "nanos": 100000000}]}}}]}
        with patch.object(module, "urlopen", return_value=io.BytesIO(json.dumps(data).encode())) as call:
            result = module.compute("Lorena, SP", "Santos, SP", "test-key")
        req = call.call_args.args[0]
        payload = json.loads(req.data)
        self.assertEqual(payload["extraComputations"], ["TOLLS"])
        self.assertEqual(payload["origin"]["address"], "Lorena, SP")
        self.assertNotIn("test-key", req.full_url)
        self.assertEqual(result["prices"][0]["units"], "17")
        self.assertEqual(result["tollStatus"], "estimated")

    def test_missing_price_is_not_zero(self):
        for advisory, status in (({}, "not_reported"), ({"tollInfo": {}}, "unknown")):
            data = {"routes": [{"travelAdvisory": advisory}]}
            with patch.object(module, "urlopen", return_value=io.BytesIO(json.dumps(data).encode())):
                self.assertEqual(module.compute("A", "B", "test")["tollStatus"], status)

    def test_no_route(self):
        with patch.object(module, "urlopen", return_value=io.BytesIO(b"{}")):
            with self.assertRaises(ValueError):
                module.compute("A", "B", "test")


if __name__ == "__main__":
    unittest.main()
