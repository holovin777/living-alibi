import importlib.util
from pathlib import Path
import tempfile
import unittest
import json

ROOT = Path(__file__).resolve().parents[2]
spec = importlib.util.spec_from_file_location("importer", ROOT/"tools/import_vigevano.py")
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)

class ImportTest(unittest.TestCase):
    def test_geometry(self):
        with tempfile.TemporaryDirectory() as d:
            path = Path(d)/"map.json"
            result = module.convert(ROOT/"tools/tests/vigevano_fixture.osm", path)
            self.assertEqual(1, result["counts"]["buildings"])
            self.assertGreater(result["counts"]["roads"], 1)
            self.assertEqual(result, json.loads(path.read_text()))
            buildings = [b for c in result["chunks"].values() for b in c["buildings"]]
            self.assertAlmostEqual(9.6, buildings[0]["height"])
            self.assertEqual(4, len(buildings[0]["points"]))
            self.assertAlmostEqual(0, result["spawn"][1])
            self.assertEqual(2, result["schema"])
            self.assertEqual(9, result["detail_version"])
            self.assertEqual(1, result["counts"]["benches"])
            self.assertEqual(1, result["counts"]["trees"])
            self.assertGreater(result["counts"]["water_segments"], 0)
            water = [r for c in result["chunks"].values() for r in c["water"]]
            self.assertTrue(all(r["width"] == 4 and r["kind"] == "canal" for r in water))
            self.assertGreater(result["counts"]["tree_row_trees"], 0)
            self.assertEqual(1, result["counts"]["land_areas"])
            self.assertEqual("farmland", result["land"]["40"]["kind"])
            self.assertGreaterEqual(sum("40" in c["land"] for c in result["chunks"].values()), 2)
            roads = [r for c in result["chunks"].values() for r in c["roads"]]
            self.assertTrue(all("kind" in r and "sidewalk" in r and "oneway" in r for r in roads))
            self.assertTrue(all(r["bridge"] and not r["tunnel"] for r in roads))
            graph = result["graph"]
            self.assertEqual({"5", "6"}, set(graph["nodes"]))
            self.assertEqual({"6": 6}, graph["signals"])
            self.assertEqual(1, result["counts"]["crossings"])
            self.assertEqual(1, result["counts"]["signals"])
            edge = graph["edges"][0]
            self.assertTrue(edge["walk"] and edge["drive_ab"] and edge["drive_ba"])
            self.assertGreater(edge["meters"], 50)
            self.assertEqual(30, edge["speed_ab"])
            self.assertEqual(30, edge["speed_ba"])
    def test_pedestrian_square_is_a_filled_area(self):
        with tempfile.TemporaryDirectory() as d:
            source = Path(d)/"square.osm"
            import xml.etree.ElementTree as ET
            tree = ET.parse(ROOT/"tools/tests/vigevano_fixture.osm")
            original = next(w for w in tree.getroot().findall("way") if any(t.get("k")=="building" for t in w.findall("tag")))
            square = ET.SubElement(tree.getroot(), "way", {"id":"33439855"})
            for nd in original.findall("nd"):
                ET.SubElement(square, "nd", {"ref":nd.get("ref")})
            for key, value in (("highway","pedestrian"),("area","yes"),("name","Piazza Ducale")):
                ET.SubElement(square,"tag",{"k":key,"v":value})
            tree.write(source, encoding="utf-8")
            result = module.convert(source, Path(d)/"map.json")
            self.assertEqual("paved_square", result["land"]["square-33439855"]["kind"])
            self.assertTrue(any(l["name"]=="Piazza Ducale" for l in result["landmarks"]))
    def test_speed_targets(self):
        self.assertEqual(72, module.driving_limit({"highway":"trunk","maxspeed":"90"}))
        self.assertEqual(25, module.driving_limit({"highway":"primary","junction":"roundabout"}))
        self.assertEqual(48, module.driving_limit({"highway":"primary","maxspeed":"30 mph"}))
        self.assertEqual(20, module.driving_limit({"highway":"secondary","maxspeed":"50","maxspeed:forward":"20"}, "forward"))
        self.assertEqual(50, module.driving_limit({"highway":"secondary","maxspeed":"IT:urban"}))

    def test_access(self):
        self.assertEqual((True,False,"no"), module.access({"highway":"footway"}))
        self.assertEqual((False,False,"no"), module.access({"highway":"residential","access":"private"}))
        self.assertEqual((True,True,"-1"), module.access({"highway":"residential","oneway":"-1"}))
    def test_road_details(self):
        self.assertEqual((False, True, "yes"), module.access({"highway":"motorway_link"}))
        self.assertEqual((True, True, "yes"), module.access({"highway":"residential","junction":"roundabout"}))
        self.assertEqual(7.2, module.road_width({"highway":"primary","width":"7.2 m"}))
        self.assertEqual(6.0, module.road_width({"highway":"primary","lanes":"2"}))
        self.assertEqual(5, module.road_width({"highway":"residential","width":"NaN"}))
        with tempfile.TemporaryDirectory() as d:
            result = module.convert(ROOT/"tools/tests/vigevano_fixture.osm", Path(d)/"wide.json", module.WIDE_BBOX, "wide")
            self.assertEqual("wide", result["region"])
            self.assertEqual(list(module.WIDE_BBOX), result["bounds"])
            self.assertEqual(list(module.ORIGIN), result["origin"])
            self.assertTrue(all("surface" in r and "junction" in r for c in result["chunks"].values() for r in c["roads"]))

    def test_project_origin(self):
        self.assertEqual([0.0,0.0], module.project(*module.ORIGIN))

if __name__ == "__main__":
    unittest.main()
