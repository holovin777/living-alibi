package com.holovin.npclife;

/** Stock and service for the existing fictional Bar Centrale. No duplicated cash ledger. */
final class CafeLife {
    private CafeLife(){}
    static final String STOCK="cafe:coffee-portions";
    static final String ACCOUNT="shop-assistant";
    static final String SUPPLIER=FoodSupplyLife.SUPPLIER;
    static final int CAPACITY=64;
    static final int OPEN=420, CLOSE=1260;

    // Existing saves receive a one-time opening inventory; zero is never reset.
    static int stock(TownLife.Town t){return t.industryStocks.getOrDefault(STOCK,CAPACITY);}
    static boolean staff(TownLife.Citizen c){
        return c.alive&&c.employed&&c.workplace==TownLife.Place.CAFE&&"Barista".equals(c.occupation);
    }
    static long staffCount(TownLife.Town t){return t.people.values().stream().filter(CafeLife::staff).count();}
    static long onDuty(TownLife.Town t,WorldState s){
        return t.people.values().stream().filter(CafeLife::staff)
            .filter(c->c.place==TownLife.Place.CAFE&&c.travelRemaining==0&&"WORKING".equals(c.activity)&&!EmploymentLife.sick(c,s.day)&&!NpcJusticeLife.confined(t,c,s)).count();
    }
    static boolean open(TownLife.Town t,WorldState s){
        return s.minute>=OPEN&&s.minute<CLOSE&&!FireRecoveryLife.closed(t,TownLife.Place.CAFE)
            &&(!StaffingLife.enabled(t)||onDuty(t,s)>0);
    }
    static boolean open(TownLife.Town t,int day,int minute){
        var s=new WorldState();s.day=day;s.minute=minute;return open(t,s);
    }
    static void consume(TownLife.Town t){
        int n=stock(t);if(n<=0)throw new IllegalArgumentException("Coffee sold out.");
        t.industryStocks.put(STOCK,n-1);
    }
    // One purchased gameplay portion costs one credit, imported from the existing
    // regional supplier. Preserve cash across the shared retail accounts.
    static int restock(TownLife.Town t,int requested){
        int n=Math.min(Math.max(0,requested),Math.min(CAPACITY-stock(t),t.employerFunds.getOrDefault(ACCOUNT,0)));
        if(n<=0||!SupplyChainLife.pay(t,ACCOUNT,SUPPLIER,n))return 0;
        t.industryStocks.put(STOCK,stock(t)+n);
        return n;
    }
    static void tick(TownLife.Town t,WorldState s){
        if((s.minute==480||s.minute==720||s.minute==960)&&FoodSupplyLife.once(t,"cafe-import",s.day,s.minute))
            restock(t,24);
    }
}
