package com.holovin.npclife;

import java.util.*;
import static com.holovin.npclife.TownLife.Place.*;

/** Separate fictional businesses; reuse the existing stock and cash ledgers. */
final class VenueLife {
    private VenueLife(){}
    static final List<TownLife.Place> PLACES=List.of(PIZZERIA,GELATERIA,RESTAURANT,PHARMACY,BARBERSHOP,SUPERMARKET,HOTEL);
    static boolean isVenue(TownLife.Place p){return p!=null&&PLACES.contains(p);}
    static TownLife.Place workplace(String role){return switch(role==null?"":role){
        case "Pizzaiolo"->PIZZERIA;case "Gelataio"->GELATERIA;case "Restaurant cook"->RESTAURANT;
        case "Pharmacist"->PHARMACY;case "Barber"->BARBERSHOP;case "Supermarket clerk"->SUPERMARKET;case "Hotel receptionist"->HOTEL;default->null;};}
    static String account(TownLife.Place p){return switch(p){
        case PIZZERIA->"pizzeria";case GELATERIA->"gelateria";case BARBERSHOP->"barber";case PHARMACY->"pharmacy";
        case RESTAURANT->"restaurant";case HOTEL->"hotel";case SUPERMARKET->"shop-assistant";default->throw new IllegalArgumentException("Not a venue");};}
    static int opens(TownLife.Place p){return switch(p){case PIZZERIA,GELATERIA,RESTAURANT->660;case BARBERSHOP->540;case HOTEL->420;default->480;};}
    static int closes(TownLife.Place p){return switch(p){case PIZZERIA,GELATERIA,RESTAURANT,HOTEL->1320;case SUPERMARKET->1200;default->1140;};}
    static boolean open(TownLife.Place p,int minute){return isVenue(p)&&minute>=opens(p)&&minute<closes(p);}
    private static String shiftKey(TownLife.Citizen c){return "venue:shift:"+c.id;}
    static int shift(TownLife.Town t,TownLife.Citizen c){
        return t.industryStocks.getOrDefault(shiftKey(c),Math.floorMod(c.personalSeed,2)+1)-1;
    }
    static boolean scheduled(TownLife.Town t,TownLife.Citizen c,int day,int minute){
        var p=workplace(c.occupation);
        if(p==null||c.workplace!=p||!open(p,minute))return false;
        int middle=(opens(p)+closes(p))/2;
        return shift(t,c)==0?minute<middle+60:minute>=middle-60;
    }
    static boolean preparing(TownLife.Town t,TownLife.Citizen c,int minute){
        var p=workplace(c.occupation);
        if(p==null||c.workplace!=p)return false;
        int start=shift(t,c)==0?opens(p):(opens(p)+closes(p))/2-60;
        int lead=Math.min(180,Math.max(15,TownLife.travelTime(c.home,p)+10));
        return minute>=start-lead&&minute<start;
    }
    static boolean balanceShifts(TownLife.Town t){
        boolean changed=false;
        for(var p:PLACES){
            var staff=t.people.values().stream().filter(c->c.alive&&c.employed&&c.age>=18&&c.age<67&&c.workplace==p&&workplace(c.occupation)==p)
                .sorted(Comparator.comparing(c->c.id)).toList();
            for(int i=0;i<staff.size();i++){
                String key=shiftKey(staff.get(i));int shift=1+i%2;
                if(t.industryStocks.getOrDefault(key,0)!=shift){t.industryStocks.put(key,shift);changed=true;}
            }
        }
        return changed;
    }
    static boolean payHour(TownLife.Town t,TownLife.Citizen c){
        var p=workplace(c.occupation);
        if(p==null||c.workplace!=p||RetailLife.foodRole(c.occupation))return false;
        String account=account(p);
        int cash=t.employerFunds.getOrDefault(account,0);
        if(cash>=8){t.employerFunds.put(account,cash-8);c.money=Math.addExact(c.money,8);}
        return true;
    }
    static long staffCount(TownLife.Town t,TownLife.Place p){
        return t.people.values().stream().filter(c->c.alive&&c.employed&&c.workplace==p&&workplace(c.occupation)==p).count();
    }
    static long dutyCount(TownLife.Town t,WorldState s,TownLife.Place p){
        return t.people.values().stream().filter(c->c.alive&&c.employed&&c.place==p&&c.workplace==p&&workplace(c.occupation)==p&&c.travelRemaining==0&&"WORKING".equals(c.activity)&&!NpcJusticeLife.confined(t,c,s)).count();
    }
    static boolean onDuty(TownLife.Town t,WorldState s,TownLife.Place p){return dutyCount(t,s,p)>0;}
    static boolean migrate(TownLife.Town t,WorldState s){
        boolean changed=false;
        for(var c:t.people.values()){
            var p=workplace(c.occupation);
            if(p!=null&&c.employed&&!RelationshipBoundaryLife.controlled(t,c)&&c.workplace!=p&&(c.workplace==CENTRO||c.workplace==CLINIC)){
                c.workplace=p;changed=true;
            }
        }
        // Establish new companies once; existing payroll accounts are preserved.
        if(t.industryStocks.putIfAbsent("venues:established",1)==null){
            for(var p:List.of(RESTAURANT,PHARMACY,HOTEL))t.employerFunds.putIfAbsent(account(p),500);
            changed=true;
        }
        // Fill new roles from available residents or genuine surplus staff, never the player.
        if(StaffingLife.enabled(t))for(var role:StaffingLife.ROLES){
            if(!isVenue(role.workplace())||!StaffingLife.funded(t,role))continue;
            while(StaffingLife.count(t,role)<role.target()){
                var candidate=t.people.values().stream().filter(c->StaffingLife.eligible(t,c,s))
                    .filter(c->!c.employed||c.workplace!=role.workplace()&&(StaffingLife.role(c.occupation)==null||StaffingLife.count(t,StaffingLife.role(c.occupation))>StaffingLife.role(c.occupation).target()))
                    .findFirst().orElse(null);
                if(candidate==null)break;
                StaffingLife.assign(t,s,candidate,role,true);changed=true;
            }
        }
        return balanceShifts(t)||changed;
    }
    static TownLife.Place outing(TownLife.Citizen c,int day,int minute){
        if(c.age<18||c.health<50||c.fatigue>=75)return null;
        int slot=Math.floorMod(c.personalSeed+day*17L,7);
        var place=PLACES.get(slot);
        int start=opens(place)+Math.floorMod(c.personalSeed/17+day,Math.max(1,closes(place)-opens(place)-60));
        return minute>=start&&minute<start+60?place:null;
    }
    record Offer(String id,String label,int price,int minutes,String stock,int relief){}
    static List<Offer> offers(TownLife.Place p){
        if(!isVenue(p))return List.of();
        return switch(p){
            case PIZZERIA->List.of(new Offer("pizza","Pizza Margherita",7,15,"pizza",65));
            case GELATERIA->List.of(new Offer("gelato","Gelato",3,10,"gelato",20));
            case RESTAURANT->List.of(new Offer("pasta","Pasta / Piatto di pasta",8,25,"pasta",50));
            case SUPERMARKET->List.of(new Offer("bread","Bread / Pane",3,2,"bread",35),new Offer("water","Water / Acqua",1,2,"water",40),new Offer("milk","Milk / Latte",2,2,"milk",25),new Offer("vegetables","Vegetables / Verdure",3,2,"vegetables",25));
            case PHARMACY->List.of(new Offer("basic-care","Basic care (game) / Assistenza di base",5,10,"",0));
            case BARBERSHOP->List.of(new Offer("short","Short haircut / Taglio corto",8,20,"",0),new Offer("classic","Classic haircut / Taglio classico",8,20,"",0),new Offer("shave","Shave / Barba",6,15,"",0));
            case HOTEL->List.of(new Offer("room","Room and rest / Camera e riposo",35,60,"",0));
            default->List.of();
        };
    }
    static List<Offer> offers(TownLife.Town t,TownLife.Place p){
        if(p==RESTAURANT&&StaffingLife.enabled(t))
            return RestaurantKitchenLife.RECIPES.stream().map(r->{
                var offer=new Offer(r.id(),r.name(),r.price(),25,r.id(),r.relief());
                return new Offer(offer.id(),offer.label(),DiningManagementLife.price(t,p,offer),offer.minutes(),offer.stock(),offer.relief());
            }).toList();
        return offers(p).stream().map(o->new Offer(o.id(),o.label(),DiningManagementLife.price(t,p,o),o.minutes(),o.stock(),o.relief())).toList();
    }
    static int stock(TownLife.Town t,TownLife.Place p,Offer o){
        return p==RESTAURANT&&StaffingLife.enabled(t)?RestaurantKitchenLife.stock(t,o.stock()):t.retailStock.getOrDefault(o.stock(),0);
    }
    static void takeStock(TownLife.Town t,TownLife.Place p,Offer o){
        if(p==RESTAURANT&&StaffingLife.enabled(t))RestaurantKitchenLife.take(t,o.stock());
        else t.retailStock.merge(o.stock(),-1,Integer::sum);
    }
    static String guestKey(TownLife.Town t){var c=RebirthLife.child(t);return "hotel:guest:"+(RebirthLife.linkedAdult(t,c)?c.id:"visitor-"+t.player.incarnation);}
    static boolean available(TownLife.Town t,WorldState s,TownLife.Place p,Offer o,int money,int health){
        return open(p,s.minute)&&s.minute+o.minutes<=closes(p)&&money>=o.price&&onDuty(t,s,p)
            &&(o.stock.isEmpty()||stock(t,p,o)>0)
            &&(p!=PHARMACY||health<100&&(!RebirthLife.linkedAdult(t,RebirthLife.child(t))||EducationLife.get(t,RebirthLife.child(t),"last-first-aid")<s.day))
            &&(p!=HOTEL||t.industryStocks.getOrDefault(guestKey(t),0)<s.day&&t.industryStocks.getOrDefault("hotel:rooms:"+s.day,0)<8);
    }
    static void customer(TownLife.Town t,WorldState s,TownLife.Citizen c){
        if(!isVenue(c.place)||!c.alive||c.travelRemaining>0||"WORKING".equals(c.activity)||RebirthLife.linkedAdult(t,c)||s.minute%15!=0)return;
        String key="venue:visit:"+c.id;
        if(t.industryStocks.getOrDefault(key,0)==s.day||c.money<15)return;
        if(!Set.of(PIZZERIA,GELATERIA,RESTAURANT,SUPERMARKET).contains(c.place)||c.hunger<35&&c.thirst<35)return;
        boolean served=false;
        for(var o:offers(t,c.place)){
            if(!available(t,s,c.place,o,c.money-10,c.health))continue;
            if(o.stock.equals("water")&&c.thirst<35||!o.stock.equals("water")&&c.hunger<35)continue;
            takeStock(t,c.place,o);
            c.money-=o.price;t.employerFunds.merge(account(c.place),o.price,Math::addExact);
            if(o.stock.equals("water"))c.thirst=Math.max(0,c.thirst-o.relief);else c.hunger=Math.max(0,c.hunger-o.relief);
            DiningManagementLife.sale(t,c.place,o.price());
            t.industryStocks.put(key,s.day);served=true;break;
        }
        if(c.hunger>=35||served)DiningChoiceLife.feedback(t,s,c,c.place,served);
    }
}
