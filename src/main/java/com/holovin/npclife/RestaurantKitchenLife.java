package com.holovin.npclife;

import java.util.List;
import static com.holovin.npclife.TownLife.Place.RESTAURANT;

/** Finished restaurant meals are distinct from retail raw ingredients. */
final class RestaurantKitchenLife {
    private RestaurantKitchenLife(){}
    static final String ACCOUNT="restaurant";
    record Recipe(String id,String name,int price,int cost,int relief,List<String> ingredients){}
    static final List<Recipe> RECIPES=List.of(
        new Recipe("pasta","Pasta al pomodoro",8,3,50,List.of("pasta","vegetables")),
        new Recipe("omelette","Frittata",6,3,45,List.of("eggs","vegetables")),
        new Recipe("risotto","Risotto alle verdure",9,4,60,List.of("rice","vegetables")));
    static String key(String id){return "restaurant:meal:"+id;}
    static int stock(TownLife.Town t,String id){return t.industryStocks.getOrDefault(key(id),0);}
    static int prepare(TownLife.Town t,Recipe r,int requested){
        int n=Math.min(Math.max(0,requested),Math.max(0,12-stock(t,r.id())));
        // Consume delivered ingredients first: they were already paid for.
        // Purchase any missing portion from the market at the recipe's original cost.
        for(String item:r.ingredients())n=Math.min(n,Math.max(0,t.retailStock.getOrDefault(item,0))+RestaurantSupplyLife.shelf(t,item));
        int cost=0;
        while(n>0){
            cost=marketCost(t,r,n);
            if(cost<=t.employerFunds.getOrDefault(ACCOUNT,0))break;
            n--;
        }
        if(n<=0||cost>0&&!SupplyChainLife.pay(t,ACCOUNT,FoodSupplyLife.SHOP,cost))return 0;
        for(String item:r.ingredients()){
            int own=Math.min(n,RestaurantSupplyLife.shelf(t,item));
            if(own>0)t.industryStocks.merge(RestaurantSupplyLife.shelfKey(item),-own,Math::addExact);
            if(n>own)t.retailStock.merge(item,own-n,Math::addExact);
        }
        t.industryStocks.merge(key(r.id()),n,Math::addExact);
        return n;
    }
    static int marketCost(TownLife.Town t,Recipe r,int n){
        int cost=0;
        for(int i=0;i<r.ingredients().size();i++){
            String item=r.ingredients().get(i);
            int unit=i==0?r.cost()-2:2;
            cost+=Math.max(0,n-RestaurantSupplyLife.shelf(t,item))*unit;
        }
        return cost;
    }
    static void take(TownLife.Town t,String id){
        if(stock(t,id)<=0)throw new IllegalArgumentException("Restaurant dish sold out.");
        t.industryStocks.merge(key(id),-1,Math::addExact);
    }
    static void tick(TownLife.Town t,WorldState s){
        if(!StaffingLife.enabled(t)||s.minute%60!=0||!VenueLife.open(RESTAURANT,s.minute)||FireRecoveryLife.closed(t,RESTAURANT))return;
        if(!FoodSupplyLife.once(t,"restaurant-kitchen",s.day,s.minute))return;
        long cooks=t.people.values().stream().filter(c->c.alive&&c.employed&&"Restaurant cook".equals(c.occupation)
            &&c.workplace==RESTAURANT&&c.place==RESTAURANT&&c.travelRemaining==0&&"WORKING".equals(c.activity)
            &&!EmploymentLife.sick(c,s.day)&&!NpcJusticeLife.confined(t,c,s)).count();
        int remaining=(int)Math.min(24,cooks*3);
        for(int i=0;i<RECIPES.size()&&remaining>0;i++){
            var recipe=RECIPES.get(Math.floorMod(s.day+s.minute/60+i,RECIPES.size()));
            remaining-=prepare(t,recipe,Math.min(remaining,(int)cooks));
        }
    }
}
