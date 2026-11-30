import unittest
from geo_ducale import enrich, castle_stair_candidates, square_lamps, square_cafe_tables

def fixture(motor=False):
    nodes={"a":[-8,2.6],"b":[8,2.6]}
    return {"chunks":{"0,0":{"buildings":[{"id":"rear","height":9,"kind":"yes","points":[[-8,-6],[8,-6],[8,0],[-8,0]]}]}},
            "land":{"square-33439855":{"points":[[-12,0],[12,0],[12,40],[-12,40]]}},
            "graph":{"nodes":nodes,"edges":[{"a":"a","b":"b","drive_ab":True,"width":3}] if motor else []}}

class DucaleTest(unittest.TestCase):
    def test_open_gallery_and_idempotence(self):
        city=fixture()
        self.assertEqual(1,enrich(city))
        building=city["chunks"]["0,0"]["buildings"][0]
        run=next(iter(building["ducale_porticoes"].values()))
        self.assertEqual(run["bays"]+1,len(run["columns"]))
        self.assertEqual(2.6,run["depth"])
        previous=repr(run)
        self.assertEqual(1,enrich(city))
        self.assertEqual(previous,repr(next(iter(building["ducale_porticoes"].values()))))

    def test_bramante_is_not_a_shop_arcade(self):
        city=fixture()
        city["chunks"]["0,0"]["buildings"][0]["id"]="200362886"
        self.assertEqual(0,enrich(city))

    def test_castle_buildings_are_not_shop_arcades(self):
        for osm_id in ("200362884", "200362885", "200362892", "200362885-passage-a"):
            city=fixture()
            city["chunks"]["0,0"]["buildings"][0]["id"]=osm_id
            self.assertEqual(0,enrich(city))

    def test_stair_candidates_keep_blocked_route_state(self):
        city=fixture()
        chunk=city["chunks"]["0,0"]
        chunk["buildings"][0]["id"]="200362886"
        chunk["roads"]=[{"id":"stairs","kind":"steps","a":[-8,2.6],"b":[8,2.6],"width":3},
                        {"id":"far","kind":"steps","a":[100,100],"b":[110,100],"width":2}]
        city["graph"]["edges"]=[{"a":"a","b":"b","walk":False}]
        result=castle_stair_candidates(city)
        self.assertEqual(["stairs"],[r["osm_id"] for r in result])
        self.assertFalse(result[0]["segments"][0]["walk"])
        city["graph"]["edges"][0]["walk"]=True
        self.assertTrue(castle_stair_candidates(city)[0]["segments"][0]["walk"])

    def test_square_lamps_prefer_mapped_positions(self):
        city=fixture()
        city["land"]["square-33439855"]["points"]=[[0,0],[100,0],[100,40],[0,40]]
        city["chunks"]["0,0"]["mapped_lamps"]=[{"id":"actual","point":[20,20]}]
        self.assertEqual([{"id":"actual","point":[20,20],"mapped":True}],square_lamps(city))

    def test_cafe_tables_need_mapped_site_and_clear_space(self):
        city=fixture()
        self.assertEqual([],square_cafe_tables(city))
        city["chunks"]["0,0"]["cafe_sites"]=[{"id":"real","point":[0,0],"outdoor_seating":"yes"}]
        tables=square_cafe_tables(city)
        self.assertTrue(tables)
        self.assertEqual(tables,square_cafe_tables(city))
        self.assertTrue(all(t["cafe_id"]=="real" and len(t["footprint"])==4 for t in tables))
        city["chunks"]["0,0"]["cafe_sites"][0]["outdoor_seating"]="no"
        self.assertEqual([],square_cafe_tables(city))

    def test_motor_lane_blocks_extension(self):
        city=fixture(True)
        self.assertEqual(0,enrich(city))

if __name__=="__main__":
    unittest.main()
