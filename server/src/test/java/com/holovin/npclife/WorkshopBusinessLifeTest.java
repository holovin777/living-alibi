package com.holovin.npclife;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.holovin.npclife.TownLife.Place.*;
class WorkshopBusinessLifeTest {
    @Test void stockOrdersConserveCashAndPartsAndReportsRetainCompletedDay(){
        var s=new WorldState();s.day=3;s.minute=600;
        var t=TownLife.create(s);t.industryStocks.put(StaffingLife.ENABLED,1);
        var c=t.get("marco");c.alive=true;c.employed=true;c.occupation="Mechanic";c.workplace=WORKSHOP;c.place=WORKSHOP;c.travelRemaining=0;c.activity="WORKING";
        t.employerFunds.put("technician",50);t.employerFunds.put("machinist",20);
        t.industryStocks.put(IndustryLife.FACTORY_PARTS,2);t.technicalMaterials.put("spare-parts",0);
        assertEquals(2,WorkshopBusinessLife.restock(t,s));
        assertEquals(40,t.employerFunds.get("technician"));assertEquals(30,t.employerFunds.get("machinist"));
        assertEquals(0,t.industryStocks.get(IndustryLife.FACTORY_PARTS));assertEquals(2,t.technicalMaterials.get("spare-parts"));
        assertEquals(0,WorkshopBusinessLife.restock(t,s));
        WorkshopBusinessLife.receipt(t,s,15);WorkshopBusinessLife.partUsed(t,s);WorkshopBusinessLife.completed(t,s);
        s.day++;WorkshopBusinessLife.open(t,s);
        var report=WorkshopBusinessLife.view(t.copy()).history().getFirst();
        assertEquals(3,report.day());assertEquals(15,report.receipts());assertEquals(10,report.partsCost());
        assertEquals(2,report.partsBought());assertEquals(1,report.repairs());assertEquals(1,report.partsUsed());
        assertEquals(0,WorkshopBusinessLife.view(t).today().receipts());
    }
}
