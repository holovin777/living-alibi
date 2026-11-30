package com.holovin.npclife;

/** Stock and service for the existing fictional Bar Centrale. No duplicated cash ledger. */
final class CafeLife {
    private CafeLife(){}
    static final String STOCK="cafe:coffee-portions";
    static final String ACCOUNT="bar-centrale";
    static final String LEGACY_ACCOUNT="shop-assistant";
    static final String SUPPLIER=FoodSupplyLife.SUPPLIER;
    static final int CAPACITY=64;
    static final int OPEN=420, CLOSE=1260;

    // Split the existing retail purse once, including for older saves.
    // Preserve zero balances: insolvency is not a reason to re-seed cash.
    static void ensure(TownLife.Town t){
        if(t.employerFunds.containsKey(ACCOUNT))return;
        int retail=Math.max(0,t.employerFunds.getOrDefault(LEGACY_ACCOUNT,0));
        int capital=Math.min(300,retail/5);
        t.employerFunds.put(ACCOUNT,0);
        if(capital>0)SupplyChainLife.pay(t,LEGACY_ACCOUNT,ACCOUNT,capital);
    }
    // Existing saves receive a one-time opening inventory; zero is never reset.
    static int stock(TownLife.Town t){return t.industryStocks.getOrDefault(STOCK,CAPACITY);}
    static final int WATER_CAPACITY=48, BREAD_CAPACITY=32;
    static String shelfKey(String account,String item){
        if(!java.util.Set.of("water","bread").contains(item))throw new IllegalArgumentException("Unknown cafe shelf item.");
        return "cafe:shelf:"+account+":"+item;
    }
    static int shelf(TownLife.Town t,String account,String item){
        return t.industryStocks.getOrDefault(shelfKey(account,item),0);
    }
    static int serviceStock(TownLife.Town t,String item){
        return StaffingLife.enabled(t)?shelf(t,ACCOUNT,item):t.retailStock.getOrDefault(item,0);
    }
    static void takeServiceStock(TownLife.Town t,String item){
        if(StaffingLife.enabled(t)){takeShelf(t,ACCOUNT,item);return;}
        if(serviceStock(t,item)<=0)throw new IllegalArgumentException("Cafe item sold out.");
        t.retailStock.merge(item,-1,Math::addExact);
    }
    static void takeShelf(TownLife.Town t,String account,String item){
        int n=shelf(t,account,item);
        if(n<=0)throw new IllegalArgumentException("Cafe item sold out.");
        t.industryStocks.put(shelfKey(account,item),n-1);
    }
    // Paid wholesale transfer: money and stock move between actual accounts.
    static int buyShelf(TownLife.Town t,String account,String item,int requested){
        if(!t.employerFunds.containsKey(account)||account.equals(LEGACY_ACCOUNT))return 0;
        int capacity=item.equals("water")?WATER_CAPACITY:BREAD_CAPACITY;
        int cost=item.equals("water")?1:2;
        int available=Math.max(0,t.retailStock.getOrDefault(item,0));
        int n=Math.min(Math.max(0,requested),Math.min(Math.max(0,capacity-shelf(t,account,item)),Math.min(available,Math.max(0,t.employerFunds.getOrDefault(account,0))/cost)));
        if(n<=0||!SupplyChainLife.pay(t,account,LEGACY_ACCOUNT,n*cost))return 0;
        t.retailStock.put(item,available-n);
        t.industryStocks.put(shelfKey(account,item),shelf(t,account,item)+n);
        return n;
    }
    static void ensureShelves(TownLife.Town t){
        for(String item:java.util.List.of("water","bread")){
            String key=shelfKey(ACCOUNT,item);
            if(t.industryStocks.containsKey(key))continue;
            t.industryStocks.put(key,0);
            buyShelf(t,ACCOUNT,item,8);
        }
    }
    static boolean staff(TownLife.Citizen c){
        return c.alive&&c.employed&&c.workplace==TownLife.Place.CAFE&&"Barista".equals(c.occupation);
    }
    static long staffCount(TownLife.Town t){return t.people.values().stream().filter(CafeLife::staff).count();}
    static boolean onDuty(TownLife.Town t,WorldState s,TownLife.Citizen c){
        return staff(c)&&c.place==TownLife.Place.CAFE&&c.travelRemaining==0&&"WORKING".equals(c.activity)
            &&!EmploymentLife.sick(c,s.day)&&!NpcJusticeLife.confined(t,c,s);
    }
    static long onDuty(TownLife.Town t,WorldState s){
        return t.people.values().stream().filter(c->onDuty(t,s,c)).count();
    }
    static boolean open(TownLife.Town t,WorldState s){
        return s.minute>=OPEN&&s.minute<CLOSE&&!FireRecoveryLife.closed(t,TownLife.Place.CAFE)&&!BusinessSolvencyLife.suspended(t,ACCOUNT)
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
    // One staff scan per service interval, not per guest.
    static int customers(TownLife.Town t,WorldState s){
        if(s.minute%15!=0||s.minute<OPEN||s.minute>=CLOSE||FireRecoveryLife.closed(t,TownLife.Place.CAFE)||BusinessSolvencyLife.suspended(t,ACCOUNT))return 0;
        long duty=onDuty(t,s);
        int remaining=(int)Math.min(16,duty*4),served=0;
        var guests=t.people.values().stream().filter(c->c.alive&&c.age>=18&&c.place==TownLife.Place.CAFE
            &&c.travelRemaining==0&&"FREE_TIME".equals(c.activity)&&!RebirthLife.linkedAdult(t,c)
            &&!EmploymentLife.sick(c,s.day)&&!NpcJusticeLife.confined(t,c,s)&&c.money>10
            &&t.industryStocks.getOrDefault("cafe:visit:"+c.id,0)!=s.day)
            .sorted(java.util.Comparator.comparingLong((TownLife.Citizen c)->Math.floorMod((long)c.personalSeed+s.day*7919L,65521L)).thenComparing(c->c.id)).toList();
        for(var c:guests){
            String item;
            if(c.thirst>=35)item="water";
            else if(c.hunger>=40)item="bread";
            else if(c.fatigue>=25)item="espresso";
            else continue;
            if(duty==0){
                CafeReputationLife.feedback(t,c,s.day,20,false);
                continue;
            }
            if(remaining==0){
                CafeReputationLife.feedback(t,c,s.day,40,false);
                continue;
            }
            if(item.equals("espresso")?stock(t)<=0:serviceStock(t,item)<=0){
                CafeReputationLife.feedback(t,c,s.day,30,false);
                continue;
            }
            int price=CafePricingLife.price(t,item);
            if(c.money-price<10)continue;
            if(price>CafePricingLife.cost(item)+1+(c.carefulness<60?2:0)){
                CafeReputationLife.feedback(t,c,s.day,45,false);
                continue;
            }
            int funds=Math.addExact(t.employerFunds.getOrDefault(ACCOUNT,0),price);
            if(item.equals("espresso")){consume(t);c.fatigue=Math.max(0,c.fatigue-5);}
            else{
                takeServiceStock(t,item);
                if(item.equals("water"))c.thirst=Math.max(0,c.thirst-40);
                else c.hunger=Math.max(0,c.hunger-35);
            }
            c.money-=price;t.employerFunds.put(ACCOUNT,funds);
            CafePricingLife.sale(t,item);
            CafeReputationLife.success(t,c,s.day,item,price,guests.size()>duty*4);
            t.industryStocks.put("cafe:visit:"+c.id,s.day);
            remaining--;served++;
        }
        return served;
    }
    static void tick(TownLife.Town t,WorldState s){
        if(StaffingLife.enabled(t)){ensure(t);ensureShelves(t);}
        if(BusinessSolvencyLife.suspended(t,ACCOUNT))return;
        CafePricingLife.review(t,s);
        if((s.minute==480||s.minute==720||s.minute==960)&&FoodSupplyLife.once(t,"cafe-import",s.day,s.minute)){
            restock(t,24);
            if(StaffingLife.enabled(t)){buyShelf(t,ACCOUNT,"water",16);buyShelf(t,ACCOUNT,"bread",12);}
        }
    }
}
