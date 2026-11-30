package com.holovin.npclife;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Geographic rendering adapter for the original simulation, not a second world. */
final class GeoProjection {
    record Point(double x,double z){
        double distance(Point p){return Math.hypot(x-p.x,z-p.z);}
        Point lerp(Point p,double f){return new Point(x+(p.x-x)*f,z+(p.z-z)*f);}
    }
    record EntranceFacade(String buildingId,double wallX,double wallZ,double normalX,double normalZ,double x,double z){}
    record District(String id,String label,double x,double z,EntranceFacade facade){
        District(String id,String label,double x,double z){this(id,label,x,z,null);}
    }
    record Actor(String id,double x,double z,String activity,boolean talkable,
                 String pose,double heading,String workVisual,String outfitVisual,String appearanceStage,AppearanceLife.Profile appearance){
        Actor(String id,double x,double z,String activity,boolean talkable,String pose,double heading,String workVisual,String outfitVisual,String appearanceStage){
            this(id,x,z,activity,talkable,pose,heading,workVisual,outfitVisual,appearanceStage,null);
        }
        Actor withAppearance(TownLife.Town t){
            return new Actor(id,x,z,activity,talkable,pose,heading,workVisual,outfitVisual,appearanceStage,t.people.containsKey(id)?AppearanceLife.profile(t,t.people.get(id)):null);
        }
        Actor(String id,double x,double z,String activity,boolean talkable){
            this(id,x,z,activity,talkable,"STAND",0,"","","ADULT");
        }
    }
    record Choice(String id,String label){}
    record CityService(District location,String category,String italian,boolean enterable,int occupants,boolean accessible,String status,long staff,long onDuty,int opens,int closes){}
    static final List<TownLife.Place> CITY_SERVICES=List.of(TownLife.Place.CAFE,TownLife.Place.BAKERY,TownLife.Place.MARKET,TownLife.Place.LIBRARY,TownLife.Place.OFFICE,TownLife.Place.CLINIC,TownLife.Place.SCHOOL,TownLife.Place.WORKSHOP,TownLife.Place.FACTORY,TownLife.Place.PORTICI,TownLife.Place.PARK,TownLife.Place.CENTRO,TownLife.Place.GIARDINI,TownLife.Place.STAZIONE,TownLife.Place.FUEL_STATION,TownLife.Place.PIZZERIA,TownLife.Place.GELATERIA,TownLife.Place.RESTAURANT,TownLife.Place.PHARMACY,TownLife.Place.BARBERSHOP,TownLife.Place.SUPERMARKET,TownLife.Place.HOTEL);
    static String serviceItalian(TownLife.Place p){return switch(p){
        case PIZZERIA->"Pizzeria";case GELATERIA->"Gelateria";case RESTAURANT->"Ristorante";case PHARMACY->"Farmacia";case BARBERSHOP->"Barbiere";case SUPERMARKET->"Supermercato";case HOTEL->"Albergo";case CAFE->"Bar Centrale";case BAKERY->"Panetteria";case MARKET->"Mercato";case LIBRARY->"Biblioteca";case OFFICE->"Uffici comunali";case CLINIC->"Clinica";case SCHOOL->"Scuola";case WORKSHOP->"Officina";case FACTORY->"Fabbrica";case PORTICI->"Studio tatuaggi";case PARK->"Parco";case CENTRO->"Centro storico";case GIARDINI->"Giardini comunali";case STAZIONE->"Stazione";case FUEL_STATION->"Distributore";default->p.label;};}
    static boolean serviceAccessible(TownLife.Town t,WorldState s,TownLife.Place p){
        return !FireRecoveryLife.closed(t,p)&&(VenueLife.isVenue(p)?VenueLife.open(p,s.minute)&&VenueLife.onDuty(t,s,p):p!=TownLife.Place.CAFE||CafeLife.open(t,s));
    }
    List<CityService> cityServices(TownLife.Town t,WorldState s){
        var counts=new EnumMap<TownLife.Place,Integer>(TownLife.Place.class);
        for(var c:t.people.values())if(c.alive&&c.travelRemaining==0&&indoor(c))counts.merge(c.place,1,Integer::sum);
        return CITY_SERVICES.stream().map(p->{
            boolean venue=VenueLife.isVenue(p);
            long staff=venue?VenueLife.staffCount(t,p):p==TownLife.Place.CAFE?CafeLife.staffCount(t):0,duty=venue?VenueLife.dutyCount(t,s,p):p==TownLife.Place.CAFE?CafeLife.onDuty(t,s):0;
            int opens=venue?VenueLife.opens(p):p==TownLife.Place.CAFE?420:0;
            int closes=venue?VenueLife.closes(p):p==TownLife.Place.CAFE?1260:1440;
            String status=!entranceAvailable(p)?"NO_BUILDING":(FireRecoveryLife.closed(t,p)||p==TownLife.Place.CAFE&&BusinessSolvencyLife.suspended(t,CafeLife.ACCOUNT))?"UNAVAILABLE":s.minute<opens||s.minute>=closes?"CLOSED":(venue||p==TownLife.Place.CAFE&&StaffingLife.enabled(t))&&duty==0?"NO_STAFF":"OPEN";
            return new CityService(district(p),hasInterior(p)?"INTERIOR":"PUBLIC",serviceItalian(p),hasInterior(p)&&entranceAvailable(p),counts.getOrDefault(p,0),"OPEN".equals(status),status,staff,duty,opens,closes);
        }).toList();
    }
    TownLife.Place nearestEntrance(Point at,TownLife.Citizen self){
        var choices=new ArrayList<>(CITY_SERVICES);
        choices.add(TownLife.Place.NORTH_RESIDENCES);choices.add(TownLife.Place.SOUTH_RESIDENCES);
        if(self!=null&&!choices.contains(self.home))choices.add(self.home);
        return choices.stream().filter(p->point(p)!=null).min(Comparator.comparingDouble((TownLife.Place p)->point(p).distance(at))).orElseThrow();
    }
    record PhoneJob(String id,String title,District workplace,String subject,int requiredSkill,int currentSkill,int wage,boolean funded){}
    record PhoneView(PhoneLife.Report report,List<AddressLife.Entry> contacts,BankLife.Report bank,
                     List<PhoneJob> jobs,District bankLocation,List<Choice> actions,Map<String,District> contactEntrances,DigitalLife.View digital,List<CityService> services){}
    PhoneView phone(TownLife.Town t,WorldState s){
        var report=PhoneLife.report(t,s.day,s.minute);
        var digital=DigitalLife.view(t,s);
        if(!report.available()){
            var actions=new ArrayList<Choice>();
            if(digital!=null&&digital.canPay())actions.add(new Choice("phone-digital-pay","Pay outstanding bills / Paga bollette"));
            if(digital!=null&&digital.telecom().canSubscribe())actions.add(new Choice("phone-telecom-subscribe","Activate or renew SIM / Attiva o rinnova SIM · €"+TelecomLife.FEE));
            return new PhoneView(report,List.of(),null,List.of(),null,List.copyOf(actions),Map.of(),digital,cityServices(t,s));
        }
        var jobs=CareerLife.offers().stream().map(j->new PhoneJob(j.id(),j.title(),district(j.workplace()),j.subject(),
            j.requiredSkill(),CareerLife.skill(t,j.subject()),j.wage(),t.employerFunds.getOrDefault(CareerLife.payrollAccount(j.id()),0)>=j.wage())).toList();
        var actions=new ArrayList<Choice>();
        if(t.player.travelRemaining==0&&!t.player.cycling){
            for(var c:report.dialContacts()){
                if(c.connected()){
                    actions.add(new Choice("phone-out:hangup:"+c.residentId(),"Hang up / Chiudi"));
                    actions.add(new Choice("phone-out:invite-coffee:"+c.residentId(),"Invite for coffee / Invita al bar"));
                    actions.add(new Choice("phone-out:ask-home-visit:"+c.residentId(),"Ask to visit / Chiedi visita"));
                    if(t.player.ownsHouse)actions.add(new Choice("phone-out:invite-my-home:"+c.residentId(),"Invite home / Invita a casa"));
                }else actions.add(new Choice("phone-out:dial:"+c.residentId(),"Call / Chiama "+c.name()));
            }
            for(var c:report.calls()){
                if("RINGING".equals(c.status())){
                    actions.add(new Choice("phone-call:answer:"+c.residentId(),"Answer / Rispondi "+c.name()));
                    actions.add(new Choice("phone-call:decline:"+c.residentId(),"Decline / Rifiuta"));
                }else if(c.invitation())actions.add(new Choice("phone-call:accept:"+c.residentId(),"Accept invitation / Accetta"));
            }
            for(var m:report.messages())if(m.reply().isEmpty()){
                actions.add(new Choice("phone-reply:1:"+m.residentId(),"Positive reply / Rispondi sì"));
                actions.add(new Choice("phone-reply:2:"+m.residentId(),"Not today / Non oggi"));
            }
        }
        if(FireServiceLife.canReport(t))actions.add(new Choice("phone-fire-report","Report fire / Chiama vigili del fuoco"));
        if(AmbulanceLife.canCall(t,s))actions.add(new Choice("phone-ambulance","Call ambulance / Chiama ambulanza"));
        var contacts=AddressLife.contacts(t);
        var locations=new LinkedHashMap<String,District>();
        for(var contact:contacts){
            int building=AddressLife.sharedBuilding(t,contact.residentId());
            if(building>=1&&building<=3)locations.put(contact.residentId(),entrance(building));
        }
        return new PhoneView(report,contacts,BankLife.report(t),jobs,district(TownLife.Place.OFFICE),List.copyOf(actions),Map.copyOf(locations),digital,cityServices(t,s));
    }
    record Interior(String id,String label,double x,double z,int occupants){}
    record Weather(String season,String sky,int temperatureC,boolean raining,boolean snowing){}
    static Weather weather(WorldState s){
        var w=WeatherLife.at(s.day,s.minute);
        return new Weather(w.season().name(),w.sky().name(),w.temperatureC(),w.raining(),w.snowing());
    }
    record CivilianCar(String id,String district,int ownerIndex,double x,double z,double heading,String plate){}
    record ParkedBus(String id,double x,double z,double heading,String plate){}
    record Patrol(String id,double x,double z,double heading,boolean responding){}
    record TrafficCar(String id,double x,double z,double heading,String kind,int condition,String trip,List<Point> route,double distance,String plate){}
    record ActionResult(String message,District arrival){}
    record View(int day,int minute,int population,int commuting,List<Actor> residents,
                District playerDistrict,District nearestDistrict,boolean canEnter,
                boolean alive,boolean confined,boolean rebirth,int money,int hunger,int thirst,int health,int fatigue,int hygiene,
                String carDistrict,boolean cycling,District parkedCar,District parkedBicycle,
                int carFuel,int carCondition,String jobId,List<Choice> actions,List<GeoLocalActions.Item> pockets,GeoGroceryBag.View groceries,List<GeoLocalActions.Mark> tattoos,CivilianCar civilianCar,ParkedBus parkedBus,ParkedBus parkedTruck,ParkedBus parkedScooter,ParkedBus parkedMotorcycle,ParkedBus ownedScooter,ParkedBus ownedMotorcycle,String ownedCarPlate,List<DrivingSchoolLife.Progress> drivingLicenses,RoadPoliceLife.View roadPolice,List<VehicleDocumentsLife.Document> vehicleDocuments,RoadAccidentLife.View roadAccidents,TowServiceLife.View towService,AmbulanceLife.View ambulance,FireServiceLife.View fireService,List<FireRecoveryLife.District> fireRecovery,FireHousingLife.View fireHousing,HomeInsuranceLife.View homeInsurance,HouseholdInsuranceLife.View householdInsurance,BusinessInsuranceLife.View businessInsurance,List<BusinessSolvencyLife.Firm> businessSolvency,List<BusinessCreditLife.Loan> businessCredit,List<BusinessOwnershipLife.Firm> businessOwnership,FireDutyLife.View fireDuty,FireVisual fireVisual,JusticeLife.View justice,int vehicleThefts,List<Patrol> patrols,List<TrafficCar> traffic,Interior interior,Weather weather,PhoneView phone,BusinessLife.Status enterprise,GeoLife.View life,GeoWork.View work,List<GeoOffice.Remark> officeRemarks,GeoCommerce.View commerce,GeoProperty.View property,GeoProperty.Scenery propertyScenery,List<District> entrances,List<CommercialPropertyLife.Plot> commercialPlots,List<ResidentialDevelopmentLife.View> residentialPlots,List<IndustrialExpansionLife.View> industrialProjects,List<InfrastructureDevelopmentLife.View> infrastructureProjects,List<TransportDevelopmentLife.View> transportProjects,MunicipalBusFleetLife.View municipalBusFleet,RegionalRailLife.View regionalRail,int pedestrianImpactSerial,String pedestrianEmergencyStatus,VehicleParkingLife.Pose ownedCarParking,VehicleDamageLife.View ownedCarParts,District homeLocation,List<GeoLife.HouseholdMember> household,List<WorkshopQueueLife.Bay> workshopBays,WorkshopBusinessLife.View workshopBusiness){}
    record Step(String id,double cost){}
    record Route(List<Point> points,double meters){
        Point at(double fraction){
            double remaining=Math.max(0,Math.min(1,fraction))*meters;
            for(int i=1;i<points.size();i++){
                Point a=points.get(i-1),b=points.get(i);double d=a.distance(b);
                if(d>0&&remaining<=d)return a.lerp(b,remaining/d);
                remaining-=d;
            }
            return points.get(points.size()-1);
        }
    }
    final GeoFreeSpace freeSpace=new GeoFreeSpace();
    final Map<String,Point> nodes=new TreeMap<>();
    final Map<String,List<String>> edges=new TreeMap<>();
    final Map<String,Point> motorNodes=new TreeMap<>();
    final Map<String,List<String>> motorEdges=new TreeMap<>();
    final Map<String,Integer> motorSpeed=new HashMap<>();
    final Map<String,Integer> signalOffsets=new HashMap<>();
    final List<Point> markedCrossings=new ArrayList<>();
    private record RoadSegment(Point a,Point b){}
    private final Map<Grid,List<RoadSegment>> crossingRoads=new HashMap<>();
    boolean signalGreen(String from,String to,long seconds){
        if(!signalOffsets.containsKey(to))return true;
        Point a=motorNodes.get(from),b=motorNodes.get(to);
        int t=Math.floorMod(seconds+signalOffsets.get(to)+(Math.abs(b.x-a.x)>Math.abs(b.z-a.z)?17:0),34);
        return t<12;
    }
    int speedLimit(String from,String to){return motorSpeed.getOrDefault(from+"\t"+to,36);}
    final EnumMap<TownLife.Place,String> anchors=new EnumMap<>(TownLife.Place.class);
    private final Map<Integer,District> residentialEntrances=new LinkedHashMap<>();
    private final EnumMap<TownLife.Place,EntranceFacade> facades=new EnumMap<>(TownLife.Place.class);
    private boolean facadeData=false;
    record CafeSeat(String id,Point point,Point approach,double heading){}
    private final List<CafeSeat> cafeSeats=new ArrayList<>();
    private final EnumMap<TownLife.Place,List<VehicleParkingLife.Pose>> parkingBays=new EnumMap<>(TownLife.Place.class);
    final Map<String,Route> routes=new LinkedHashMap<>(128,.75f,true){
        @Override protected boolean removeEldestEntry(Map.Entry<String,Route> e){return size()>512;}
    };
    final Map<String,Optional<Route>> motorRoutes=new LinkedHashMap<>(128,.75f,true){
        @Override protected boolean removeEldestEntry(Map.Entry<String,Optional<Route>> e){return size()>512;}
    };
    private record Grid(int x,int z){}
    private static Grid grid(Point p){return new Grid((int)Math.floor(p.x/100),(int)Math.floor(p.z/100));}
    GeoProjection(Path graph)throws IOException{
        var rows=Files.readAllLines(graph);
        for(String row:rows){
            String[] p=row.split("\t");
            freeSpace.read(p);
            if(p[0].equals("CAFE_TABLE")&&p.length==4){
                double x=Double.parseDouble(p[2]),z=Double.parseDouble(p[3]);
                for(int side:new int[]{-1,1})cafeSeats.add(new CafeSeat(p[1]+":"+side,new Point(x+side*.64,z),new Point(x+side*1.45,z),side*Math.PI/2));
            }
            if(p[0].equals("CROSSING")&&p.length>=3)markedCrossings.add(new Point(Double.parseDouble(p[1]),Double.parseDouble(p[2])));
            if(p[0].equals("N")){nodes.put(p[1],new Point(Double.parseDouble(p[2]),Double.parseDouble(p[3])));edges.put(p[1],new ArrayList<>());}
            if(p[0].equals("M")){motorNodes.put(p[1],new Point(Double.parseDouble(p[2]),Double.parseDouble(p[3])));motorEdges.put(p[1],new ArrayList<>());}
        }
        for(String row:rows){
            String[] p=row.split("\t");
            if(p[0].equals("S")&&motorNodes.containsKey(p[1]))signalOffsets.put(p[1],Integer.parseInt(p[2]));
            if(p[0].equals("D")&&motorNodes.containsKey(p[1])&&motorNodes.containsKey(p[2])){
                motorEdges.get(p[1]).add(p[2]);
                int limit=p.length>=4?Math.max(5,Math.min(72,Integer.parseInt(p[3]))):36;
                motorSpeed.merge(p[1]+"\t"+p[2],limit,Math::min);
            }
            if(p[0].equals("E")&&nodes.containsKey(p[1])&&nodes.containsKey(p[2])){
                edges.get(p[1]).add(p[2]);edges.get(p[2]).add(p[1]);
            }
        }
        for(var entry:motorEdges.entrySet())for(String to:entry.getValue()){
            var a=motorNodes.get(entry.getKey());var b=motorNodes.get(to);var segment=new RoadSegment(a,b);
            var lo=grid(new Point(Math.min(a.x,b.x),Math.min(a.z,b.z)));var hi=grid(new Point(Math.max(a.x,b.x),Math.max(a.z,b.z)));
            for(int x=lo.x;x<=hi.x;x++)for(int z=lo.z;z<=hi.z;z++)crossingRoads.computeIfAbsent(new Grid(x,z),k->new ArrayList<>()).add(segment);
        }
        // The exporter already provides building-to-road links. Use these to
        // distinguish built-up streets from isolated rural tracks.
        var buildings=new HashMap<Grid,Integer>();
        for(String row:rows){
            String[] p=row.split("\\t");
            if(p.length>=3&&p[0].equals("B")&&nodes.containsKey(p[2]))
                buildings.merge(grid(nodes.get(p[2])),1,Integer::sum);
        }
        Set<String> largest=largest();
        if(largest.size()<2)throw new IllegalArgumentException("No connected walking network");
        var available=new TreeSet<>(largest);
        double minX=largest.stream().mapToDouble(id->nodes.get(id).x).min().orElseThrow();
        double maxX=largest.stream().mapToDouble(id->nodes.get(id).x).max().orElseThrow();
        double minZ=largest.stream().mapToDouble(id->nodes.get(id).z).min().orElseThrow();
        double maxZ=largest.stream().mapToDouble(id->nodes.get(id).z).max().orElseThrow();
        var places=new ArrayList<>(PlayerLife.publicPlaces());
        places.remove(TownLife.Place.CENTRO);places.add(0,TownLife.Place.CENTRO);
        // Legacy core cells occupy the first 5x5 slots of a 21x21 fictional
        // grid. They are NOT the northwest corner of the real geographic map.
        // Anchor the core around the map origin, before allocating rural blocks.
        places.sort(Comparator.comparingInt(p->VenueLife.isVenue(p)?4:p==TownLife.Place.CENTRO?0:p==TownLife.Place.NORTH_RESIDENCES||p==TownLife.Place.SOUTH_RESIDENCES?1:CityExpansionLife.outer(p)?3:2));
        var urban=new HashSet<String>();
        for(String id:largest){
            Grid g=grid(nodes.get(id));int count=0;
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
                count+=buildings.getOrDefault(new Grid(g.x+x,g.z+z),0);
            if(count>=8)urban.add(id);
        }
        for(var p:places){
            var c=CityExpansionLife.cell(p);
            boolean core=!CityExpansionLife.outer(p);
            Point desired=VenueLife.isVenue(p)?point(switch(p){case PHARMACY->TownLife.Place.CLINIC;case SUPERMARKET->TownLife.Place.MARKET;case HOTEL->TownLife.Place.STAZIONE;default->TownLife.Place.CENTRO;}):core?new Point((c.x()-1)*220.0,(c.y()-1)*250.0):new Point(
                minX+(maxX-minX)*(c.x()+.5)/CityExpansionLife.WIDTH,
                minZ+(maxZ-minZ)*(c.y()+.5)/CityExpansionLife.HEIGHT);
            Set<String> candidates=available.isEmpty()?largest:available;
            if(VenueLife.isVenue(p)){
                var reserved=new HashSet<String>();
                anchors.forEach((place,node)->{if(!CityExpansionLife.outer(place))reserved.add(node);});
                var local=new HashSet<>(largest);local.removeAll(reserved);
                candidates=local.isEmpty()?largest:local;
            }
            boolean housing=p==TownLife.Place.NORTH_RESIDENCES||p==TownLife.Place.SOUTH_RESIDENCES;
            if(housing||core){
                // Keep real streets and connected routes; only the logical
                // district anchor moves. Small test graphs may lack B records.
                var built=candidates.stream().filter(urban::contains).toList();
                if(!built.isEmpty())candidates=new HashSet<>(built);
            }
            String id=candidates.stream().min(Comparator.comparingDouble((String n)->nodes.get(n).distance(desired)).thenComparing(n->n)).orElseThrow();
            anchors.put(p,id);available.remove(id);
        }
        anchors.put(TownLife.Place.MARCO_HOME,anchors.get(TownLife.Place.NORTH_RESIDENCES));
        anchors.put(TownLife.Place.ELENA_HOME,anchors.get(TownLife.Place.SOUTH_RESIDENCES));
        var candidatesByNode=new ArrayList<EntranceFacade>();
        for(String row:rows){
            String[] d=row.split("\\t");
            if(d.length!=10||!d[0].equals("DOOR")||!largest.contains(d[2]))continue;
            facadeData=true;
            var door=new EntranceFacade(d[1],Double.parseDouble(d[4]),Double.parseDouble(d[5]),Double.parseDouble(d[6]),Double.parseDouble(d[7]),Double.parseDouble(d[8]),Double.parseDouble(d[9]));
            var approach=new Point(door.x(),door.z());
            if(!freeSpace.clear(approach,.45))continue;
            var street=nodes.get(d[2]);
            if(approach.distance(street)>120)continue;
            // Avoid placing an entrance on the inaccessible side of another building.
            boolean clear=true;
            for(int step=1;step<=8;step++)if(!freeSpace.clear(approach.lerp(street,step/8.0),.32)){clear=false;break;}
            if(clear)candidatesByNode.add(door);
        }
        var usedBuildings=new HashSet<String>();
        var buildingsToAssign=new ArrayList<TownLife.Place>();
        for(var p:places)if(hasInterior(p)||p==TownLife.Place.NORTH_RESIDENCES||p==TownLife.Place.SOUTH_RESIDENCES||residential(p))buildingsToAssign.add(p);
        // Homes and food services are assigned first, each to a separate building.
        buildingsToAssign.sort(Comparator.comparingInt(p->p==TownLife.Place.NORTH_RESIDENCES||p==TownLife.Place.SOUTH_RESIDENCES?0:VenueLife.isVenue(p)?1:2));
        for(var p:buildingsToAssign){
            var anchor=nodes.get(anchors.get(p));
            var chosen=candidatesByNode.stream().filter(d->!usedBuildings.contains(d.buildingId()))
                .filter(d->new Point(d.x(),d.z()).distance(anchor)<=180)
                .min(Comparator.comparingDouble((EntranceFacade d)->new Point(d.x(),d.z()).distance(anchor)).thenComparing(EntranceFacade::buildingId)).orElse(null);
            if(chosen!=null){facades.put(p,chosen);usedBuildings.add(chosen.buildingId());}
        }
        if(facades.containsKey(TownLife.Place.NORTH_RESIDENCES))facades.put(TownLife.Place.MARCO_HOME,facades.get(TownLife.Place.NORTH_RESIDENCES));
        if(facades.containsKey(TownLife.Place.SOUTH_RESIDENCES))facades.put(TownLife.Place.ELENA_HOME,facades.get(TownLife.Place.SOUTH_RESIDENCES));
        var north=point(TownLife.Place.NORTH_RESIDENCES);
        var south=point(TownLife.Place.SOUTH_RESIDENCES);
        // The walking graph contains no cadastral doors. Use deterministic public
        // approach points along its connected edges, not private home coordinates.
        var second=north;
        for(String id:new TreeSet<>(edges.get(anchors.get(TownLife.Place.NORTH_RESIDENCES)))){
            var next=nodes.get(id);
            double length=north.distance(next);
            if(length>=10){second=north.lerp(next,Math.min(12,length)/length);break;}
            if(length>north.distance(second))second=next;
        }
        residentialEntrances.put(1,new District("1",AddressLife.label(1),north.x,north.z));
        residentialEntrances.put(2,new District("2",AddressLife.label(2),second.x,second.z));
        residentialEntrances.put(3,new District("3",AddressLife.label(3),south.x,south.z));
    }
    Set<String> largest(){
        Set<String> seen=new HashSet<>(),largest=Set.of();
        for(String root:nodes.keySet()){
            if(!seen.add(root))continue;
            var component=new HashSet<String>();var queue=new ArrayDeque<String>();queue.add(root);
            while(!queue.isEmpty()){
                String id=queue.remove();component.add(id);
                for(String next:edges.get(id))if(seen.add(next))queue.add(next);
            }
            if(component.size()>largest.size())largest=component;
        }
        return largest;
    }
    Point point(TownLife.Place p){
        var door=facades.get(p);
        return door==null?nodes.get(anchors.get(p)):new Point(door.x(),door.z());
    }
    boolean entranceAvailable(TownLife.Place p){return !facadeData||!hasInterior(p)||facades.containsKey(p);}
    boolean nearServiceEntrance(TownLife.Place p,Point at){
        return entranceAvailable(p)&&point(p)!=null&&point(p).distance(at)<=(facades.containsKey(p)?4.0:18.0);
    }
    District district(TownLife.Place p){Point at=point(p);return new District(p.name(),p.label,at.x,at.z,facades.get(p));}
    District entrance(int building){return residentialEntrances.get(building);}
    boolean nearEntrance(int building,Point at){
        var door=entrance(building);
        return door!=null&&new Point(door.x(),door.z()).distance(at)<=4;
    }
    List<District> nearbyEntrances(Point at){
        return residentialEntrances.values().stream()
            .filter(d->new Point(d.x(),d.z()).distance(at)<=80).toList();
    }
    TownLife.Place nearest(Point at){
        return PlayerLife.publicPlaces().stream().min(Comparator.comparingDouble((TownLife.Place p)->point(p).distance(at))).orElseThrow();
    }
    Route route(TownLife.Place from,TownLife.Place to){
        String a=anchors.get(from),b=anchors.get(to),key=a+":"+b;
        var cached=routes.get(key);if(cached!=null)return cached;
        var distance=new HashMap<String,Double>();var prev=new HashMap<String,String>();
        var queue=new PriorityQueue<Step>(Comparator.comparingDouble(Step::cost).thenComparing(Step::id));
        distance.put(a,0.0);queue.add(new Step(a,0));
        while(!queue.isEmpty()){
            var e=queue.remove();if(e.cost>distance.getOrDefault(e.id,Double.POSITIVE_INFINITY))continue;
            if(e.id.equals(b))break;
            for(String next:edges.get(e.id)){
                double d=e.cost+nodes.get(e.id).distance(nodes.get(next));
                if(d<distance.getOrDefault(next,Double.POSITIVE_INFINITY)){
                    distance.put(next,d);prev.put(next,e.id);queue.add(new Step(next,d));
                }
            }
        }
        var points=new ArrayList<Point>();
        for(String at=b;at!=null;at=prev.get(at)){points.add(nodes.get(at));if(at.equals(a))break;}
        Collections.reverse(points);
        var result=new Route(List.copyOf(points),distance.getOrDefault(b,0.0));routes.put(key,result);return result;
    }
    Point position(TownLife.Citizen c){
        if(c.travelRemaining>0&&c.place!=c.destination){
            int duration=Math.max(1,TownLife.travelTime(c.place,c.destination));
            return route(c.place,c.destination).at(1.0-c.travelRemaining/(double)duration);
        }
        Point at=point(c.place);int h=c.id.hashCode();
        // Spread genuine public-space residents around their anchor without
        // putting them inside building footprints. No additional actors.
        double radius=outdoor(c)?3+Math.floorMod(h,15):1.8;
        double angle=Math.floorMod(h/31,360)*Math.PI/180.0;
        for(int attempt=0;attempt<8;attempt++){
            double a=angle+attempt*Math.PI/4;
            var candidate=new Point(at.x+radius*Math.cos(a),at.z+radius*Math.sin(a));
            if(freeSpace.clear(candidate,0.45))return candidate;
        }
        return at;
    }
    // Leisure walks advance through the same free-space geometry. Some adults
    // take a direct path across public space, including streets where available.
    private Point roadIntersection(Point a,Point b,RoadSegment road){
        double ax=b.x-a.x,az=b.z-a.z,bx=road.b.x-road.a.x,bz=road.b.z-road.a.z;
        double den=ax*bz-az*bx;
        if(Math.abs(den)<1e-8)return null;
        double dx=road.a.x-a.x,dz=road.a.z-a.z;
        double t=(dx*bz-dz*bx)/den,u=(dx*az-dz*ax)/den;
        return t>.02&&t<.98&&u>=0&&u<=1?a.lerp(b,t):null;
    }
    private boolean safeLeisureCrossing(Point a,Point b){
        var g=grid(a);
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)for(var road:crossingRoads.getOrDefault(new Grid(g.x+x,g.z+z),List.of())){
            var crossing=roadIntersection(a,b,road);
            if(crossing!=null&&markedCrossings.stream().noneMatch(p->p.distance(crossing)<5))return false;
        }
        return true;
    }
    Point leisurePosition(TownLife.Citizen c,WorldState s){
        Point base=position(c);
        if(c.travelRemaining>0||c.age<18||!Set.of("FREE_TIME","OUTSIDE_HOME","SOCIALIZING").contains(c.activity))return base;
        int seed=c.id.hashCode();
        if(Math.floorMod(seed+s.day,4)==0)return base;
        double angle=Math.floorMod(seed/17,360)*Math.PI/180;
        double length=c.carefulness<45?12:5;
        Point end=new Point(base.x()+Math.cos(angle)*length,base.z()+Math.sin(angle)*length);
        for(int step=0;step<=24;step++)if(!freeSpace.clear(base.lerp(end,step/24.0),.45))return base;
        if(c.carefulness>=45&&!safeLeisureCrossing(base,end))return base;
        int phase=Math.floorMod(s.minute+seed,16);
        double progress=(phase<=8?phase:16-phase)/8.0;
        return base.lerp(end,progress);
    }
    // Seats are assigned from actual outdoor residents, never added actors.
    // Use a stable position and global order so every viewer sees the same guests.
    Map<String,CafeSeat> squareGuests(TownLife.Town t,WorldState s){
        if(cafeSeats.isEmpty()||s.minute<420||s.minute>=1260||WeatherLife.at(s.day,s.minute).raining()||WeatherLife.at(s.day,s.minute).snowing())return Map.of();
        var guests=new LinkedHashMap<String,CafeSeat>();
        var taken=new HashSet<String>();
        String reserved=GeoTerraceService.reservedSeat(t,s);
        if(!reserved.isEmpty())taken.add(reserved);
        var candidates=t.people.values().stream().filter(c->c.alive&&c.age>=18&&c.travelRemaining==0&&c.place==TownLife.Place.CENTRO
            &&"FREE_TIME".equals(c.activity)&&outdoor(c)&&!RebirthLife.linkedAdult(t,c)&&!NpcTransportLife.displaced(t,c,s)
            &&!PedestrianImpactLife.fallen(t,s,c)&&!PedestrianEmergencyLife.waiting(t,c)&&!NpcJusticeLife.confined(t,c,s)
            &&Math.floorMod(c.id.hashCode()+s.day+s.minute/45,3)==0)
            .sorted(Comparator.comparing(c->c.id)).toList();
        for(var c:candidates){
            var at=position(c);
            CafeSeat chosen=null;double best=12;
            for(var seat:cafeSeats){
                double distance=at.distance(seat.approach());
                if(taken.contains(seat.id())||distance>=best)continue;
                boolean clear=true;
                for(int step=0;step<=12;step++)if(!freeSpace.clear(at.lerp(seat.approach(),step/12.0),.35)){clear=false;break;}
                if(!clear||!safeLeisureCrossing(at,seat.approach()))continue;
                chosen=seat;best=distance;
            }
            if(chosen!=null){taken.add(chosen.id());guests.put(c.id,chosen);}
            if(taken.size()==cafeSeats.size())break;
        }
        return guests;
    }
    String nearFreeTerraceSeatId(TownLife.Town t,WorldState s,Point player){
        if(!freeSpace.clear(player,.30))return "";
        var occupied=new HashSet<>(squareGuests(t,s).values());
        return cafeSeats.stream().filter(seat->!occupied.contains(seat)&&seat.approach().distance(player)<.62)
            .min(Comparator.comparingDouble(seat->seat.approach().distance(player))).map(CafeSeat::id).orElse("");
    }
    boolean nearFreeTerraceSeat(TownLife.Town t,WorldState s,Point player){
        return !nearFreeTerraceSeatId(t,s,player).isEmpty();
    }
    // The side of a table is not its occupied chair approach. Keep a waiter
    // outside the furniture footprint and reject unsafe routes in both directions.
    boolean terraceRouteClear(Point from,Point to){
        double distance=from.distance(to);
        if(distance>45||distance<.5||!safeLeisureCrossing(from,to))return false;
        int steps=Math.max(1,(int)Math.ceil(distance/.25));
        for(int step=0;step<=steps;step++)
            if(!freeSpace.clear(from.lerp(to,step/(double)steps),.35))return false;
        return true;
    }
    record TerraceRound(Point origin,Point target,Point table){}
    List<TerraceRound> terraceRounds(Point origin){
        if(origin==null)return List.of();
        var result=new ArrayList<TerraceRound>();
        for(var seat:cafeSeats){
            if(!seat.id().endsWith(":-1"))continue;
            var table=new Point(seat.point().x()+.64,seat.point().z());
            for(int side:new int[]{-1,1}){
                var target=new Point(table.x(),table.z()+side*1.55);
                if(terraceRouteClear(origin,target)){
                    result.add(new TerraceRound(origin,target,table));break;
                }
            }
        }
        return List.copyOf(result);
    }
    TerraceRound terraceOrderRound(Point origin,String seatId){
        if(origin==null||seatId==null)return null;
        for(var seat:cafeSeats){
            if(!seat.id().equals(seatId))continue;
            double side=seat.id().endsWith(":-1")?-1:1;
            var table=new Point(seat.point().x()-side*.64,seat.point().z());
            for(int offset:new int[]{-1,1}){
                var target=new Point(table.x(),table.z()+offset*1.55);
                if(terraceRouteClear(origin,target))return new TerraceRound(origin,target,table);
            }
        }
        return null;
    }
    Actor terraceWaiter(TownLife.Town t,WorldState s){
        if(cafeSeats.isEmpty()||s.minute<CafeLife.OPEN||s.minute>=CafeLife.CLOSE||FireRecoveryLife.closed(t,TownLife.Place.CAFE)||BusinessSolvencyLife.suspended(t,CafeLife.ACCOUNT))return null;
        var weather=WeatherLife.at(s.day,s.minute);
        if(weather.raining()||weather.snowing())return null;
        // Leave at least one on-duty employee inside the cafe.
        var staff=t.people.values().stream().filter(c->CafeLife.onDuty(t,s,c)&&!RebirthLife.linkedAdult(t,c)
            &&!NpcTransportLife.displaced(t,c,s)&&!PedestrianImpactLife.fallen(t,s,c)&&!PedestrianEmergencyLife.waiting(t,c))
            .sorted(Comparator.comparing(c->c.id)).limit(2).toList();
        if(staff.size()<2||!entranceAvailable(TownLife.Place.CAFE))return null;
        var origin=point(TownLife.Place.CAFE);
        var order=GeoTerraceService.pending(t,s);
        var cleanup=GeoTerraceService.cleanup(t,s);
        TerraceRound round;
        double fraction;
        String work="TRAY",pose="TERRACE_WAIT";
        Point look;
        if(order!=null){
            round=terraceOrderRound(origin,order.seat());
            if(round==null)return null;
            int elapsed=GeoTerraceService.now(s)-order.ready();
            if(elapsed<-2)return null;
            fraction=Math.max(0,Math.min(1,(elapsed+2)/2.0));
            look=elapsed<0?round.target():round.table();
            work="TRAY_"+order.item().toUpperCase(Locale.ROOT);
            if(elapsed>=0)pose="TERRACE_SERVE";
        }else if(cleanup!=null){
            round=terraceOrderRound(origin,cleanup.seat());
            if(round==null)return null;
            int elapsed=GeoTerraceService.now(s)-cleanup.start();
            fraction=elapsed==0?1:Math.max(0,1-(elapsed-1)/2.0);
            look=elapsed==0?round.table():round.origin();
            work="TRAY_EMPTY";
            if(elapsed==0)pose="TERRACE_SERVE";
        }else{
            var rounds=terraceRounds(origin);
            if(rounds.isEmpty())return null;
            int minute=s.minute-CafeLife.OPEN,phase=minute%24;
            if(phase>=22)return null;
            round=rounds.get(Math.floorMod(minute/24+s.day,rounds.size()));
            fraction=phase<9?phase/9.0:phase<13?1:(22-phase)/9.0;
            look=phase<9?round.target():phase<13?round.table():round.origin();
        }
        var at=round.origin().lerp(round.target(),fraction);
        double heading=Math.atan2(-(look.x()-at.x()),-(look.z()-at.z()));
        var worker=staff.getLast();
        return new Actor(worker.id,at.x(),at.z(),"WORKING",false,pose,heading,work,"CAFE_APRON",GameSession.appearanceStage(worker));
    }
    // Multiple commuters can share the same route and tick. Assign distinct
    // nearby positions in stable identity order, also used by speech validation.
    void separatePedestrians(List<Actor> actors){separatePedestrians(actors,null);}
    void separatePedestrians(List<Actor> actors,Actor conversation){
        actors.sort(Comparator.comparingInt((Actor a)->conversation!=null&&a.id().equals(conversation.id())?0:1).thenComparing(Actor::id));
        var occupied=new ArrayList<Point>();
        for(var a:actors)if(a.pose().equals("TERRACE_SIT")||a.pose().equals("TERRACE_WAIT")||a.pose().equals("TERRACE_SERVE"))occupied.add(new Point(a.x(),a.z()));
        for(int i=0;i<actors.size();i++){
            var a=actors.get(i);
            if(a.pose().equals("TERRACE_SIT")||a.pose().equals("TERRACE_WAIT")||a.pose().equals("TERRACE_SERVE"))continue;
            var origin=new Point(a.x(),a.z());
            Point chosen=null;
            for(int step=0;step<=120;step++){
                double angle=step*2.399963229728653;
                double radius=step==0?0:0.78*Math.sqrt(step);
                var candidate=new Point(origin.x()+Math.cos(angle)*radius,origin.z()+Math.sin(angle)*radius);
                if(!freeSpace.clear(candidate,0.35))continue;
                if(occupied.stream().anyMatch(p->p.distance(candidate)<0.78))continue;
                chosen=candidate;break;
            }
            if(chosen==null){if(!freeSpace.clear(origin,.35)){actors.remove(i--);continue;}chosen=origin;}
            occupied.add(chosen);
            actors.set(i,new Actor(a.id(),chosen.x(),chosen.z(),a.activity(),a.talkable(),a.pose(),a.heading(),a.workVisual(),a.outfitVisual(),a.appearanceStage()));
        }
    }
    static boolean ownHome(TownLife.Town t,WorldState s){
        var p=t.player;
        return p.place==HousingLife.HOUSE_DISTRICT&&p.ownsHouse||
            p.place==HousingLife.DISTRICT&&HousingLife.active(p,s.day,s.minute);
    }
    static boolean residential(TownLife.Place p){return p==HousingLife.DISTRICT||p==HousingLife.HOUSE_DISTRICT;}
    List<Actor> homeActors(TownLife.Town t,WorldState s,TownLife.Place place){
        var visit=IntercomLife.apartment(t,s.day,s.minute);
        if(visit==null||!"VISITING".equals(visit.status()))return List.of();
        var host=t.people.get(visit.residentId());
        var members=t.people.values().stream().filter(c->HouseholdLife.availableMember(host,c))
            .sorted(Comparator.comparing((TownLife.Citizen c)->!c.id.equals(host.id)).thenComparing(c->c.id)).limit(8).toList();
        return GeoHome.actors(t,s,point(place),members,c->true);
    }
    List<Choice> homeChoices(TownLife.Town t,WorldState s,Point player,TownLife.Place room){
        var result=new ArrayList<Choice>();
        if(!t.player.alive||JusticeLife.confined(t)||RebirthLife.active(t)||t.player.travelRemaining>0)return result;
        var visit=IntercomLife.apartment(t,s.day,s.minute);
        if(room!=null&&residential(room)){
            if(visit!=null&&"VISITING".equals(visit.status())){
                for(String action:List.of("talk","coffee","snack","dinner","rest"))
                    result.add(new Choice("intercom:"+action+":1:"+visit.residentId(),switch(action){
                        case "talk"->"Chat / Conversa";case "coffee"->"Share coffee / Caffè";
                        case "snack"->"Share a snack / Merenda";case "dinner"->"Share dinner / Cena";
                        default->"Relax together / Riposate";}));
            }else if(ownHome(t,s)){
                result.add(new Choice("home-wash","Wash / Lavati"));
                for(var recipe:FoodLife.RECIPES)if(t.player.hunger>0&&recipe.ingredients().entrySet().stream().allMatch(e->FoodLife.quantity(t.player,e.getKey(),true)>=e.getValue()))
                    result.add(new Choice("home-cook:"+recipe.id(),"Cook / Cucina "+recipe.label()+" · "+recipe.minutes()+" min"));
                result.add(new Choice("home-sleep:1","Sleep 1 hour / Dormi 1 ora"));
                result.add(new Choice("home-sleep:8","Sleep 8 hours / Dormi 8 ore"));
                for(var item:RetailLife.PRODUCTS){
                    String id=item.id();
                    if(FoodLife.total(t.player,true)<24&&FoodLife.quantity(t.player,id,false)>0)result.add(new Choice("home-store:"+id,"Store / Conserva "+id));
                    if(FoodLife.total(t.player,false)<12&&FoodLife.quantity(t.player,id,true)>0)result.add(new Choice("home-take:"+id,"Retrieve / Prendi "+id));
                }
            }
            return List.copyOf(result);
        }
        if(room!=null||!residential(t.player.place)||point(t.player.place).distance(player)>18)return List.of();
        if(t.player.place==HousingLife.DISTRICT&&!t.player.ownsHouse)
            result.add(new Choice("home-rent","Rent guest room / Affitta stanza · €35 / 7 days"));
        if(t.player.place==HousingLife.HOUSE_DISTRICT&&!t.player.ownsHouse)
            result.add(new Choice("home-buy","Buy house / Compra casa · €320"));
        if(ownHome(t,s))result.add(new Choice("home-enter","Enter your home / Entra in casa"));
        for(var entry:AddressLife.contacts(t)){
            int building=AddressLife.sharedBuilding(t,entry.residentId());
            if(building==0||!t.player.place.name().equals(entry.district())||!nearEntrance(building,player))continue;
            String name=entry.name();
            result.add(new Choice("intercom:ring:"+building+":"+entry.residentId(),"Ring / Citofona "+name+" · "+entry.address()));
            result.add(new Choice("intercom:visit:"+building+":"+entry.residentId(),"Doorstep chat / Parla alla porta · "+name));
            if(building==1)result.add(new Choice("intercom:invite:1:"+entry.residentId(),"Ask to come inside / Chiedi di entrare · "+name));
        }
        if(visit!=null&&"INVITED".equals(visit.status())&&nearEntrance(1,player))result.add(new Choice("intercom:enter:1:"+visit.residentId(),"Accept invitation / Entra su invito"));
        return List.copyOf(result);
    }
    static boolean hasInterior(TownLife.Place p){
        return switch(p){case MARKET,BAKERY,CAFE,SCHOOL,CLINIC,WORKSHOP,LIBRARY,OFFICE,FACTORY,PORTICI,PIZZERIA,GELATERIA,RESTAURANT,PHARMACY,BARBERSHOP,SUPERMARKET,HOTEL->true;default->false;};
    }
    static boolean indoor(TownLife.Citizen c){
        return c.alive&&c.travelRemaining==0&&hasInterior(c.place)
            &&c.currentSpace().equals(TownLife.publicSpace(c.place))
            &&!PoliceLife.officer(c)&&!Set.of("SLEEPING","IN_CUSTODY","OUTSIDE_HOME","FIREFIGHTING","EVACUATED").contains(c.activity);
    }
    private List<Actor> custodyActors(TownLife.Town t,WorldState s){
        var officer=GeoCustody.officer(t,s);
        var center=point(GeoCustody.prison(t,s)?JusticeLife.PRISON_DISTRICT:TownLife.Place.OFFICE);
        var result=new ArrayList<Actor>();
        boolean yard=GeoCustody.inYard(t,s);
        if(officer!=null)result.add(new Actor(officer.id,center.x,center.z+(yard?6:3.65),"CUSTODY_DUTY",true,"GUARD",0,GameSession.workVisual(officer),GameSession.outfitVisual(officer),GameSession.appearanceStage(officer)));
        else result.add(new Actor(GeoCustodyDialogue.DUTY,center.x,center.z+(yard?6:3.65),"CUSTODY_DUTY",true,"GUARD",0,"POLICE","POLICE","ADULT"));
        int n=0;
        for(var prisoner:GeoCustody.yardResidents(t,s)){
            int routine=Math.floorMod(s.minute/15+prisoner.personalSeed,3);
            double phase=(s.minute/2.0+n*2.0)*0.13;
            double x=Math.cos(phase)*5,z=Math.sin(phase)*4;
            String activity="OUTDOOR_RECREATION",pose="STAND";
            if(routine==1){x=8+(n%3)*1.6;z=-4+(n/3)*2.0;activity="OUTDOOR_EXERCISE";pose="EXERCISE";}
            else if(routine==2){x=-7.5-(n/8)*1.8;z=-5+(n%8)*1.8;activity="OUTDOOR_REST";}
            result.add(new Actor(prisoner.id,center.x+x,center.z+z,activity,true,pose,phase,GameSession.workVisual(prisoner),GameSession.outfitVisual(prisoner),GameSession.appearanceStage(prisoner)));n++;
        }
        return List.copyOf(result);
    }
    List<Actor> workshopActors(TownLife.Town t,List<Actor> original,List<WorkshopQueueLife.Bay> bays){
        var center=point(TownLife.Place.WORKSHOP);
        var result=new ArrayList<Actor>();
        var assigned=new HashSet<String>();
        for(var bay:bays){
            var mechanic=t.people.get(bay.mechanicId());
            if(mechanic==null)continue;
            assigned.add(mechanic.id);
            double x=bay.index()==0?-3.35:3.35;
            result.add(new Actor(mechanic.id,center.x+x,center.z-1.6,"WORKING",false,"BAY_REPAIR",Math.PI,"WRENCH",GameSession.outfitVisual(mechanic),GameSession.appearanceStage(mechanic)));
        }
        int visitors=0;
        for(var actor:original){
            if(assigned.contains(actor.id()))continue;
            if(actor.z()<center.z-3.0){result.add(actor);continue;}
            if(visitors>=6)continue;
            double x=visitors%2==0?-.65:.65,z=-1.3+(visitors/2)*2.1;visitors++;
            result.add(new Actor(actor.id(),center.x+x,center.z+z,actor.activity(),actor.talkable(),"STAND",0,actor.workVisual(),actor.outfitVisual(),actor.appearanceStage()));
        }
        return List.copyOf(result);
    }
    List<Actor> interiorActors(TownLife.Town t,TownLife.Place place){
        Point center=point(place);
        var people=t.people.values().stream().filter(c->c.place==place&&indoor(c))
            .sorted(Comparator.comparing((TownLife.Citizen c)->!"WORKING".equals(c.activity))
                .thenComparing(c->!"STUDYING".equals(c.activity)).thenComparing(c->c.id)).toList();
        var result=new ArrayList<Actor>();
        int workers=0,students=0,visitors=0;
        var talking=new HashSet<>(PlayerLife.visible(t));
        for(var c:people){
            if(result.size()>=24)break;
            double x,z,heading=0;
            String pose="STAND";
            String work=GameSession.workVisual(c),outfit=GameSession.outfitVisual(c);
            if("WORKING".equals(c.activity)&&workers<6){
                x=-5+workers*2;z=-4.7;heading=Math.PI;workers++;
                pose=place==TownLife.Place.SCHOOL&&"TEACHING".equals(work)?"TEACH":
                     switch(place){case MARKET,BAKERY,CAFE,PIZZERIA,GELATERIA,RESTAURANT,PHARMACY,BARBERSHOP,SUPERMARKET,HOTEL->"SERVE";case WORKSHOP,FACTORY->"REPAIR";case CLINIC->"EXAM";default->"DESK";};
            }else if(place==TownLife.Place.SCHOOL&&"STUDYING".equals(c.activity)&&students<12){
                x=-4.5+(students%4)*3;z=-1.2+(students/4)*2.2;students++;pose="STUDY";
            }else{
                int capacity=place==TownLife.Place.SCHOOL?4:18;
                if(visitors>=capacity)continue;
                if(place==TownLife.Place.SCHOOL){x=-4.5+visitors*3;z=4.6;}
                else if(place==TownLife.Place.CAFE&&visitors<8){
                    x=visitors<4?-5.7:5.7;
                    z=(visitors%4<2?1.1:4.3)+(visitors%2==0?-.72:.72);
                    heading=visitors%2==0?Math.PI:0;
                    pose="CAFE_SIT";
                }else if(place==TownLife.Place.CAFE){
                    int standing=visitors-8;
                    x=-3+(standing%5)*1.5;z=-1.7+(standing/5)*2.4;
                }else{x=-5+(visitors%6)*2;z=-1.7+(visitors/6)*2.7;}
                visitors++;
            }
            result.add(new Actor(c.id,center.x+x,center.z+z,c.activity,talking.contains(c),
                pose,heading,work,outfit,GameSession.appearanceStage(c)));
        }
        return List.copyOf(result);
    }
    static boolean outdoor(TownLife.Citizen c){
        if(!c.alive||"IN_CUSTODY".equals(c.activity)||"REGIONAL_TRIP".equals(c.activity))return false;
        if(c.travelRemaining>0)return true;
        if(indoor(c))return false;
        return c.currentSpace().equals(TownLife.publicSpace(c.place))&&!"SLEEPING".equals(c.activity)
            &&!"STUDYING".equals(c.activity)&&(!"WORKING".equals(c.activity)||PoliceLife.officer(c));
    }
    String motorNode(Point p){
        return motorNodes.keySet().stream().filter(n->!motorEdges.get(n).isEmpty())
            .min(Comparator.comparingDouble((String n)->motorNodes.get(n).distance(p)).thenComparing(n->n)).orElse(null);
    }
    Route motorRoute(TownLife.Place from,TownLife.Place to){
        String key=from.name()+":"+to.name();var cached=motorRoutes.get(key);if(cached!=null)return cached.orElse(null);
        String a=motorNode(point(from)),b=motorNode(point(to));
        Route result=null;
        if(a!=null&&b!=null){
            var distances=new HashMap<String,Double>();var previous=new HashMap<String,String>();
            var queue=new PriorityQueue<Step>(Comparator.comparingDouble(Step::cost).thenComparing(Step::id));
            distances.put(a,0.0);queue.add(new Step(a,0));
            while(!queue.isEmpty()){
                var e=queue.remove();if(e.cost>distances.getOrDefault(e.id,Double.POSITIVE_INFINITY))continue;
                if(e.id.equals(b))break;
                for(String next:motorEdges.getOrDefault(e.id,List.of())){
                    double cost=e.cost+motorNodes.get(e.id).distance(motorNodes.get(next));
                    if(cost<distances.getOrDefault(next,Double.POSITIVE_INFINITY)){distances.put(next,cost);previous.put(next,e.id);queue.add(new Step(next,cost));}
                }
            }
            if(distances.containsKey(b)&&distances.get(b)>0){
                var points=new ArrayList<Point>();for(String at=b;at!=null;at=previous.get(at)){points.add(motorNodes.get(at));if(at.equals(a))break;}
                Collections.reverse(points);result=new Route(List.copyOf(points),distances.get(b));
            }
        }
        motorRoutes.put(key,Optional.ofNullable(result));return result;
    }
    record FireVisual(String id,double x,double z,double intensity,boolean fighting){}
    FireVisual fireVisual(TownLife.Town t,WorldState s){
        var place=FireServiceLife.site(t);if(place==null)return null;
        var state=FireServiceLife.view(t,s);
        var at=point(place);
        double intensity=state.status().equals("FIGHTING")?Math.max(.12,state.minutesRemaining()/15.0):Math.min(1,.35+Math.max(0,FireServiceLife.now(s)-FireServiceLife.get(t,"started"))/45.0);
        // Provisional district marker beside the public anchor, not a real building footprint.
        return new FireVisual("fire-"+FireServiceLife.get(t,"started"),at.x+6,at.z+6,intensity,state.status().equals("FIGHTING"));
    }
    TrafficCar fireVehicle(TownLife.Town t,WorldState s){
        var site=FireServiceLife.site(t);var state=FireServiceLife.view(t,s);
        if(site==null||!Set.of("EN_ROUTE","FIGHTING").contains(state.status()))return null;
        var route=motorRoute(FireServiceLife.DEPOT,site);if(route==null)return null;
        double fraction=state.status().equals("FIGHTING")?1:Math.max(0,Math.min(1,1-state.minutesRemaining()/(double)FireServiceLife.responseMinutes(site)));
        var at=route.at(fraction);var before=route.at(Math.max(0,fraction-.005));var after=route.at(Math.min(1,fraction+.005));
        return new TrafficCar("fire-response",at.x,at.z,Math.atan2(-(after.x-before.x),-(after.z-before.z)),"FIRE",100,
            "fire:"+FireServiceLife.get(t,"started")+(state.status().equals("FIGHTING")?":arrived":""),route.points(),fraction*route.meters(),"LA FIRE1");
    }
    TrafficCar ambulanceVehicle(TownLife.Town t,WorldState s){
        var incident=PedestrianEmergencyLife.pickup(t);
        if(incident!=null){
            boolean returning=PedestrianEmergencyLife.transporting(t);
            var route=motorRoute(returning?incident:TownLife.Place.CLINIC,returning?TownLife.Place.CLINIC:incident);
            if(route!=null){
                double f=PedestrianEmergencyLife.progress(t,s);
                var at=route.at(f);var a=route.at(Math.max(0,f-.005));var b=route.at(Math.min(1,f+.005));
                return new TrafficCar("ambulance-resident",at.x,at.z,Math.atan2(-(b.x-a.x),-(b.z-a.z)),"AMBULANCE",100,"ems:"+PedestrianEmergencyLife.get(t,PedestrianEmergencyLife.START),route.points(),f*route.meters(),"LA EMS2");
            }
        }
        var pickup=AmbulanceLife.pickup(t);
        if(pickup==null||!t.player.alive||JusticeLife.confined(t)||RebirthLife.active(t))return null;
        var state=AmbulanceLife.view(t,s);
        var route=motorRoute(TownLife.Place.CLINIC,pickup);
        if(route==null)return null;
        double fraction=Math.max(0,Math.min(1,1-state.minutesRemaining()/(double)AmbulanceLife.responseMinutes(pickup)));
        var at=route.at(fraction);
        var before=route.at(Math.max(0,fraction-.005));
        var after=route.at(Math.min(1,fraction+.005));
        double heading=Math.atan2(-(after.x-before.x),-(after.z-before.z));
        // An arrived unit holds at the final reachable road node until boarding/cancellation.
        String trip="ambulance:"+AmbulanceLife.dispatchId(t)+":"+pickup.name()+("ARRIVED".equals(state.status())?":arrived":"");
        return new TrafficCar("ambulance-response",at.x,at.z,heading,"AMBULANCE",100,trip,route.points(),fraction*route.meters(),"LA EMS1");
    }
    TrafficCar restaurantDeliveryVehicle(TownLife.Town t,WorldState s,RestaurantSupplyLife.Source source){
        var trip=RestaurantSupplyLife.trip(t,s,source);
        if(trip==null)return restaurantServiceVehicle(t,s,source);
        boolean returning=trip.phase().equals("RETURNING");
        var from=returning?TownLife.Place.RESTAURANT:trip.origin();
        var to=returning?trip.origin():TownLife.Place.RESTAURANT;
        var route=motorRoute(from,to);
        if(route==null||route.points().size()<2)return null;
        if(route.points().getFirst().distance(point(from))>60||
            route.points().getLast().distance(point(to))>60)return null;
        double f=trip.progress();
        var at=route.at(f);var before=route.at(Math.max(0,f-.005));var after=route.at(Math.min(1,f+.005));
        String id="restaurant-delivery-"+source.id();
        return new TrafficCar(id,at.x,at.z,Math.atan2(-(after.x-before.x),-(after.z-before.z)),"TRUCK",RestaurantFleetLife.condition(t,source),
            id+":"+trip.start()+(returning?":return":""),route.points(),f*route.meters(),source==RestaurantSupplyLife.FARM_SOURCE?"LA FOOD1":"LA FOOD2");
    }
    TrafficCar restaurantServiceVehicle(TownLife.Town t,WorldState s,RestaurantSupplyLife.Source source){
        var trip=RestaurantFleetLife.trip(t,s,source);
        if(trip==null||trip.phase().equals("RECOVERY"))return null;
        var route=motorRoute(trip.from(),trip.to());
        if(route==null||route.points().size()<2||route.points().getFirst().distance(point(trip.from()))>60
            ||route.points().getLast().distance(point(trip.to()))>60)return null;
        double f=trip.progress();
        var at=route.at(f);var before=route.at(Math.max(0,f-.005));var after=route.at(Math.min(1,f+.005));
        String id="restaurant-delivery-"+source.id();
        return new TrafficCar(id,at.x,at.z,Math.atan2(-(after.x-before.x),-(after.z-before.z)),"TRUCK",RestaurantFleetLife.condition(t,source),
            id+":service:"+trip.start()+(trip.phase().equals("SERVICE_RETURN")?":return":""),route.points(),f*route.meters(),
            source==RestaurantSupplyLife.FARM_SOURCE?"LA FOOD1":"LA FOOD2");
    }
    Actor restaurantLoader(TownLife.Town t,WorldState s,RestaurantSupplyLife.Source source){
        var trip=RestaurantSupplyLife.trip(t,s,source);
        var driver=RestaurantSupplyLife.driver(t,s,source);
        if(trip==null||driver==null||!Set.of("LOADING","UNLOADING").contains(trip.phase()))return null;
        var truck=restaurantDeliveryVehicle(t,s,source);
        if(truck==null)return null;
        var at=new Point(truck.x(),truck.z());
        var destination=point(trip.phase().equals("LOADING")?trip.origin():TownLife.Place.RESTAURANT);
        for(int side:new int[]{1,-1}){
            var curb=new Point(at.x()+Math.cos(truck.heading())*side*3,at.z()-Math.sin(truck.heading())*side*3);
            if(!freeSpace.clear(curb,.45)||curb.distance(destination)>60)continue;
            double heading=Math.atan2(-(destination.x-curb.x),-(destination.z-curb.z));
            return new Actor(driver.id,curb.x,curb.z,"WORKING",false,"STAND",heading,"CRATE",GameSession.outfitVisual(driver),GameSession.appearanceStage(driver));
        }
        return null;
    }
    TrafficCar movingVehicle(TownLife.Town t,TownLife.Citizen c){
        int mode=NpcTransportLife.mode(t,c);if(!NpcTransportLife.enabled(t)||mode==NpcTransportLife.WALK)return null;
        var route=motorRoute(c.place,c.destination);if(route==null)return null;
        int duration=mode==NpcTransportLife.BUS?NpcTransportLife.get(t,c,"trip-duration"):TownLife.travelTime(c.place,c.destination);
        double fraction=1.0-c.travelRemaining/(double)Math.max(1,duration);
        Point at=route.at(fraction),next=route.at(Math.min(1,fraction+.01)),prev=route.at(Math.max(0,fraction-.01));
        double heading=Math.atan2(-(next.x-prev.x),-(next.z-prev.z));
        return new TrafficCar(mode==NpcTransportLife.CAR?"npc-car-"+c.generationIndex:"bus-"+c.place.name()+"-"+c.destination.name()+"-"+NpcTransportLife.get(t,c,"bus-departure"),at.x,at.z,heading,mode==NpcTransportLife.CAR?"CAR":"BUS",mode==NpcTransportLife.CAR?NpcTransportLife.get(t,c,"condition"):100,c.place.name()+":"+c.destination.name(),route.points(),Math.max(0,Math.min(1,fraction))*route.meters(),mode==NpcTransportLife.CAR?VehicleRegistrationLife.resident(c.generationIndex):"");
    }
    ParkedBus parkedBus(TownLife.Town t,Point player){return reserveVehicle(t,player,TownLife.Place.STAZIONE,"municipal-reserve-bus");}
    ParkedBus parkedTruck(TownLife.Town t,Point player){return reserveVehicle(t,player,TownLife.Place.WORKSHOP,"freight-reserve-truck");}
    ParkedBus parkedScooter(TownLife.Town t,Point player){return parkedReserveLight(t,player,"scooter");}
    ParkedBus parkedMotorcycle(TownLife.Town t,Point player){return parkedReserveLight(t,player,"motorcycle");}
    private ParkedBus parkedReserveLight(TownLife.Town t,Point player,String kind){
        if(VehicleTheftLife.active(t))return null;
        String id="municipal-"+kind;
        var pose=VehicleTheftLife.reserveLightPose(t,kind);
        if(pose==null)return reserveVehicle(t,player,VehicleTheftLife.reserveLightDistrict(t,kind),id);
        if(new Point(pose.x(),pose.z()).distance(player)>110)return null;
        return new ParkedBus(id,pose.x(),pose.z(),pose.heading(),VehicleRegistrationLife.reserve(id));
    }
    ParkedBus ownedLight(TownLife.Town t,Point player,String kind){
        var district=LightMotorLife.parked(t,kind);
        if(district==null)return null;
        var exact=LightMotorLife.pose(t,kind);
        if(exact!=null){
            if(new Point(exact.x(),exact.z()).distance(player)>110)return null;
            return new ParkedBus("owned-"+kind,exact.x(),exact.z(),exact.heading(),VehicleRegistrationLife.personal(t,kind));
        }
        var at=point(district);
        if(at.distance(player)>110)return null;
        double offset=kind.equals("scooter")?-4.0:5.0;
        return new ParkedBus("owned-"+kind,at.x+offset,at.z+3.0,0,VehicleRegistrationLife.personal(t,kind));
    }
    private ParkedBus reserveVehicle(TownLife.Town t,Point player,TownLife.Place depot,String vehicleId){
        if(VehicleTheftLife.active(t)||t.player.place!=depot)return null;
        var station=point(depot);
        if(station.distance(player)>80)return null;
        String id=motorNode(station);
        if(id==null||station.distance(motorNodes.get(id))>25)return null;
        Point road=motorNodes.get(id),next=motorNodes.get(motorEdges.get(id).get(0));
        double dx=next.x-road.x,dz=next.z-road.z,length=Math.hypot(dx,dz);
        if(length<0.05)return null;
        // A provisional depot bay adjacent to the mapped station road.
        return new ParkedBus(vehicleId,road.x+dx/length*8-dz/length*3.5,road.z+dz/length*8+dx/length*3.5,Math.atan2(-dx,-dz),VehicleRegistrationLife.reserve(vehicleId));
    }
    private List<VehicleParkingLife.Pose> parkingBays(TownLife.Place district){
        return parkingBays.computeIfAbsent(district,p->{
            var result=new ArrayList<VehicleParkingLife.Pose>();
            var anchor=point(p);if(anchor==null)return List.of();String id=motorNode(anchor);
            if(id==null||anchor.distance(motorNodes.get(id))>100)return result;
            Point a=motorNodes.get(id);
            for(String next:new TreeSet<>(motorEdges.get(id))){
                Point b=motorNodes.get(next);double length=a.distance(b);
                if(length<8)continue;
                double dx=(b.x-a.x)/length,dz=(b.z-a.z)/length,yaw=Math.atan2(-dx,-dz);
                for(double d=5;d<Math.min(length-2,48);d+=6)for(double side:new double[]{3.3,-3.3}){
                    var at=new Point(a.x+dx*d-dz*side,a.z+dz*d+dx*side);
                    if(!freeSpace.vehicleClear(at,yaw,2,.92)||result.stream().anyMatch(v->at.distance(new Point(v.x(),v.z()))<4.5))continue;
                    result.add(new VehicleParkingLife.Pose(at.x,at.z,yaw));
                }
            }
            return List.copyOf(result);
        });
    }
    List<CivilianCar> parkedResidents(TownLife.Town t,Point player){
        var result=new ArrayList<CivilianCar>();
        var grouped=new EnumMap<TownLife.Place,List<TownLife.Citizen>>(TownLife.Place.class);
        var reserved=new EnumMap<TownLife.Place,BitSet>(TownLife.Place.class);
        for(var c:t.people.values()){
            int slot=NpcHomeParkingLife.slot(t,c);
            if(slot>=0)reserved.computeIfAbsent(c.home,k->new BitSet()).set(slot);
        }
        for(var c:t.people.values()){
            if(c==RebirthLife.child(t)||!NpcTransportLife.owns(t,c)||NpcTransportLife.mode(t,c)==NpcTransportLife.CAR||VehicleTheftLife.missing(t,c))continue;
            var district=NpcTransportLife.parked(t,c);
            if(district==null)continue;
            var exact=NpcTransportLife.parkingPose(t,c);
            if(NpcHomeParkingLife.atHomeParking(t,c)){
                if(ResidentialParkingLife.npcStored(t,c)&&GeoResidentialParking.center(this,district)!=null)continue;
                var garage=NpcHomeParkingLife.garage(t,c);
                if(garage!=null&&garagePlot(garage.id(),garage.district())!=null)continue; // inside a closed private garage
                int slot=NpcHomeParkingLife.slot(t,c);
                if(slot>=0&&slot<parkingBays(district).size()){
                    var pose=parkingBays(district).get(slot);
                    if(player.distance(new Point(pose.x(),pose.z()))<=110)result.add(parkedResident(c,district,pose));
                    continue;
                }
            }
            if(exact!=null){
                if(player.distance(new Point(exact.x(),exact.z()))<=110)result.add(parkedResident(c,district,exact));
            }else if(point(district)!=null&&point(district).distance(player)<200)grouped.computeIfAbsent(district,k->new ArrayList<>()).add(c);
        }
        for(var entry:grouped.entrySet()){
            var owners=entry.getValue();owners.sort(Comparator.comparingInt(c->c.generationIndex));
            var bays=parkingBays(entry.getKey());
            int next=0;
            var occupied=reserved.getOrDefault(entry.getKey(),new BitSet());
            for(int i=0;i<bays.size()&&next<owners.size();i++){
                if(occupied.get(i))continue;
                var pose=bays.get(i);var at=new Point(pose.x(),pose.z());
                if(at.distance(player)>110||result.stream().anyMatch(v->at.distance(new Point(v.x(),v.z()))<4.5))continue;
                result.add(parkedResident(owners.get(next++),entry.getKey(),pose));
            }
        }
        result.sort(Comparator.comparingDouble(v->player.distance(new Point(v.x(),v.z()))));
        return List.copyOf(result.subList(0,Math.min(16,result.size())));
    }
    private CivilianCar parkedResident(TownLife.Citizen c,TownLife.Place district,VehicleParkingLife.Pose pose){
        return new CivilianCar("npc-car-"+c.generationIndex,district.name(),c.generationIndex,pose.x(),pose.z(),pose.heading(),VehicleRegistrationLife.resident(c.generationIndex));
    }
    CivilianCar civilian(TownLife.Town t,Point player){
        if(VehicleTheftLife.active(t))return null;
        var parked=parkedResidents(t,player);
        return parked.isEmpty()?null:parked.getFirst();
    }
    List<Patrol> patrols(TownLife.Town t,WorldState s,Point player){
        boolean responding="REPORTED".equals(JusticeLife.view(t,s).status());
        var result=new ArrayList<Patrol>();
        for(var c:t.people.values()){
            if(!c.alive||!PoliceLife.officer(c)||!PoliceLife.scheduled(c,s.day,s.minute))continue;
            Point at=position(c);
            if(at.distance(player)>180)continue;
            String node=motorNode(at);
            if(node==null||at.distance(motorNodes.get(node))>35)continue;
            Point road=motorNodes.get(node),next=motorNodes.get(motorEdges.get(node).get(0));
            result.add(new Patrol("patrol-"+c.id,road.x,road.z,Math.atan2(-(next.x-road.x),-(next.z-road.z)),responding));
        }
        result.sort(Comparator.comparingDouble(p->new Point(p.x,p.z).distance(player)));
        return List.copyOf(result.subList(0,Math.min(6,result.size())));
    }
    private final Map<String,Optional<Point>> garagePlots=new HashMap<>();
    private final Set<TownLife.Place> physicalParking=new HashSet<>();
    Point garagePlot(String property,TownLife.Place district){
        // Resolve all finite properties in a fixed order, independent of the viewer.
        if(garagePlots.isEmpty()){
            reserveGarage("visitor",HousingLife.HOUSE_DISTRICT);
            for(var listing:HomeMarketLife.LISTINGS)reserveGarage(listing.id(),listing.district());
            for(var p:ResidentialParkingLife.DISTRICTS)reserveParking(p);
        }
        String id=property.startsWith("visitor:")?"visitor":property;
        return garagePlots.getOrDefault(id+":"+district.name(),Optional.empty()).orElse(null);
    }
    boolean physicalParking(TownLife.Place district){
        garagePlot("parking-"+district.name(),district);
        return physicalParking.contains(district);
    }
    private void reserveParking(TownLife.Place district){
        String property="parking-"+district.name();
        Point home=point(district);
        // Keep the entire driveable footprint clear of surface buildings/roads.
        // Fall back to the original abstract entrance where no suitable plot fits.
        for(int radius:new int[]{26,36,48,60,75,90,110,130})for(int step=0;step<24;step++){
            double angle=step*Math.PI/12;
            Point at=new Point(home.x+radius*Math.cos(angle),home.z+radius*Math.sin(angle));
            Point entry=GeoGarage.entrance(at);
            String node=motorNode(entry);
            if(node==null||motorNodes.get(node).distance(entry)>26||nearest(at)!=district||nearest(entry)!=district)continue;
            boolean clear=true;
            Point roadPoint=motorNodes.get(node);
            for(int i=0;i<=12;i++)if(!freeSpace.clear(entry.lerp(roadPoint,i/12.0),1.2)){clear=false;break;}
            for(int z=-30;z<=6&&clear;z+=2)for(int x=-10;x<=10;x+=2){
                Point sample=new Point(at.x+x,at.z+z);
                if(nearest(sample)!=district||!freeSpace.clear(sample,1.6)){clear=false;break;}
                Grid cell=grid(sample);
                for(int dx=-1;dx<=1&&clear;dx++)for(int dz=-1;dz<=1&&clear;dz++)
                    for(var road:crossingRoads.getOrDefault(new Grid(cell.x+dx,cell.z+dz),List.of())){
                        double rx=road.b.x-road.a.x,rz=road.b.z-road.a.z,len=rx*rx+rz*rz;
                        double f=len==0?0:Math.max(0,Math.min(1,((sample.x-road.a.x)*rx+(sample.z-road.a.z)*rz)/len));
                        if(sample.distance(road.a.lerp(road.b,f))<5){clear=false;break;}
                    }
                if(!clear)break;
            }
            if(!clear)continue;
            Point middle=new Point(at.x,at.z-12);
            if(garagePlots.values().stream().flatMap(Optional::stream).anyMatch(other->other.distance(middle)<36))continue;
            garagePlots.put(property+":"+district.name(),Optional.of(at));
            physicalParking.add(district);
            return;
        }
        reserveGarage(property,district);
    }
    private void reserveGarage(String property,TownLife.Place district){
        garagePlots.computeIfAbsent(property+":"+district.name(),key->{
            Point home=point(district);
            for(int radius:new int[]{22,26,30,36,42,48})for(int step=0;step<24;step++){
                double angle=step*Math.PI/12;
                Point at=new Point(home.x+radius*Math.cos(angle),home.z+radius*Math.sin(angle));
                Point entry=GeoGarage.entrance(at);
                if(nearest(at)!=district||!freeSpace.clear(at,6.1)||!freeSpace.clear(entry,2.4))continue;
                String node=motorNode(entry);
                if(node==null||motorNodes.get(node).distance(entry)>26)continue;
                Grid cell=grid(at);boolean roadClear=true;
                for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)
                    for(var road:crossingRoads.getOrDefault(new Grid(cell.x+dx,cell.z+dz),List.of())){
                        double x=road.b.x-road.a.x,z=road.b.z-road.a.z,len=x*x+z*z;
                        double f=len==0?0:Math.max(0,Math.min(1,((at.x-road.a.x)*x+(at.z-road.a.z)*z)/len));
                        if(at.distance(road.a.lerp(road.b,f))<10)roadClear=false;
                    }
                if(roadClear&&garagePlots.values().stream().flatMap(Optional::stream).noneMatch(other->other.distance(at)<14))return Optional.of(at);
            }
            return Optional.empty();
        });
    }
    boolean carNear(TownLife.Town t,Point player){
        var p=t.player;
        if(p.carPlace==null||p.place!=p.carPlace||ResidentialParkingLife.stored(t))return false;
        var exact=VehicleParkingLife.view(t);
        if(exact!=null)return player.distance(new Point(exact.x(),exact.z()))<=5;
        Point at=point(p.carPlace);
        return player.distance(new Point(at.x+2.5,at.z))<=5;
    }
    List<Choice> enterpriseChoices(TownLife.Town t,WorldState s,Point player,TownLife.Place room){
        var p=t.player;var result=new ArrayList<Choice>();
        if(!p.alive||p.travelRemaining>0||p.cycling||JusticeLife.confined(t)||RebirthLife.active(t)||IntercomLife.insideVisit(t,s.day,s.minute)
            ||room!=p.place||point(p.place).distance(player)>18)return List.of();
        if(room==TownLife.Place.OFFICE&&s.minute>=540&&s.minute<1020){
            var bank=BankLife.report(t);
            if(p.money>=BankLife.STEP)result.add(new Choice("bank-deposit-personal","Deposit savings / Versa · €10"));
            if(bank.personal()>0)result.add(new Choice("bank-withdraw-personal","Withdraw savings / Preleva · up to €10"));
            if(bank.businessAvailable()){
                if(p.money>=BankLife.STEP)result.add(new Choice("bank-deposit-business","Deposit business / Versa azienda · €10"));
                if(bank.business()>0)result.add(new Choice("bank-withdraw-business","Withdraw business / Preleva azienda · up to €10"));
            }
            if(bank.eligible()&&bank.debt()==0&&bank.lendable()>=BankLife.LOAN)result.add(new Choice("bank-borrow","Borrow / Prestito · €50"));
            if(bank.debt()>0&&p.money>=Math.min(BankLife.STEP,bank.debt()))result.add(new Choice("bank-repay","Repay / Rimborsa · up to €10"));
        }
        if(room==TownLife.Place.WORKSHOP){
            var b=BusinessLife.status(t,s.day);
            if(!b.yours()){
                if(p.money>=BusinessLife.REGISTRATION&&(!b.registered()||t.pastLives.containsKey(b.ownerIncarnation())))
                    result.add(new Choice("enterprise:open","Register workshop company / Apri azienda · €15"));
            }else{
                if(p.money>=10)result.add(new Choice("enterprise:invest:10","Invest in company / Investi · €10"));
                if(p.money>=25)result.add(new Choice("enterprise:invest:25","Invest in company / Investi · €25"));
                if(b.cash()>=10)result.add(new Choice("enterprise:withdraw:10","Withdraw company reserves / Preleva · €10"));
                if(!b.machine()&&b.cash()>=BusinessLife.MACHINE_PRICE)result.add(new Choice("enterprise:machine","Buy machine / Compra macchina · €25"));
                if(b.machine()&&b.machineCondition()<100&&b.cash()>=BusinessLife.SERVICE_PRICE&&t.technicalMaterials.getOrDefault("spare-parts",0)>=BusinessLife.SERVICE_PARTS)
                    result.add(new Choice("enterprise:service","Service machine / Manutenzione · €10"));
                if(b.machine()&&b.employeeId()==null&&b.cash()>=BusinessLife.SIGNING_BONUS+2*BusinessLife.HOURLY_WAGE+BusinessLife.STEEL_PRICE)
                    for(var c:BusinessLife.candidates(t,s.day))
                        result.add(new Choice("enterprise:hire:"+c.id,"Hire / Assumi "+PlayerLife.displayName(t,c)));
            }
        }
        return List.copyOf(result);
    }
    static boolean outsideAction(String id){return id.equals("fire-duty-assist")||id.startsWith("ambulance-")||id.startsWith("tow:")||id.startsWith("vehicle-docs:")||id.startsWith("license:")||id.startsWith("light:")||id.startsWith("car:")||id.startsWith("bike:")||id.equals("bike-buy")||id.startsWith("drive:")||id.startsWith("bus:");}
    List<Choice> choices(TownLife.Town t,WorldState s,Point player){
        var p=t.player;var result=new ArrayList<Choice>();
        if(!p.alive||p.travelRemaining>0||JusticeLife.confined(t)||RebirthLife.active(t)||IntercomLife.insideVisit(t,s.day,s.minute))return result;
        result.add(new Choice("rest","Rest / Riposa · 15 min"));
        for(String id:List.of("bread","water","pizza","gelato","grape-juice"))
            if(FoodLife.quantity(p,id,false)>0)result.add(new Choice("consume:"+id,"Consume / Consuma "+RetailLife.product(id).label()));
        if(point(p.place).distance(player)>18)return result;
        if(FireDutyLife.canIssueGear(t,s))result.add(new Choice("fire-duty-gear","Collect / replace protective kit · Ritira DPI · 5 min"));
        if(FireDutyLife.canStandby(t,s))result.add(new Choice("fire-duty-standby","Emergency standby / Pronta disponibilita · 120 min"));
        if(FireDutyLife.canJoin(t,s))result.add(new Choice("fire-duty-join","Join responding crew / Parti con la squadra"));
        if(FireDutyLife.canAssist(t,s))result.add(new Choice("fire-duty-assist","Support crew / Supporta la squadra · 5 min"));
        if(FireTrainingLife.canTrain(t,s))result.add(new Choice("fire-training","Firefighter course / Corso vigile del fuoco · "+FireTrainingLife.MODULES.get(FireTrainingLife.completed(t))+" · €5 · 30 min"));
        if(FireServiceLife.canService(t,s))result.add(new Choice("fire-equipment-service","Service fire equipment / Manutenzione attrezzatura · earn €5 · 30 min"));
        for(var firm:BusinessOwnershipLife.view(t)){
            String a=firm.account();
            if(BusinessOwnershipLife.canBuy(t,s,a))result.add(new Choice("firm:buy:"+a,"Acquire / Acquista "+a+" · €"+BusinessOwnershipLife.total(t,a)));
            if(BusinessOwnershipLife.canInvest(t,s,a))result.add(new Choice("firm:invest:"+a,"Invest / Investi "+a+" · €20"));
            if(BusinessOwnershipLife.canDividend(t,s,a))result.add(new Choice("firm:dividend:"+a,"Owner distribution / Preleva "+a+" · €20"));
            for(var o:BusinessManagementLife.options(t,s,a))result.add(new Choice("firm:"+o.id()+":"+a,a+" · "+o.label()));
        }
        if(HomeInsuranceLife.canBuy(t,s))result.add(new Choice("home-insurance-buy","Home insurance / Assicurazione casa · €12 · 30 days"));
        if(HomeInsuranceLife.canCollect(t,s))result.add(new Choice("home-insurance-collect","Collect home compensation / Riscuoti indennizzo"));
        if(FireRecoveryLife.canRepair(t,s,p.place))result.add(new Choice("fire-recovery-repair","Restore district / Ripristino · earn €6 · 60 min"));
        if(FireServiceLife.canReport(t))result.add(new Choice("fire-report","Report fire / Segnala incendio"));
        if(AmbulanceLife.canCall(t,s))result.add(new Choice("ambulance-call","Request ambulance / Chiama ambulanza"));
        if(AmbulanceLife.canBoard(t,s))result.add(new Choice("ambulance-board","Board ambulance / Sali in ambulanza"));
        if(p.place==TownLife.Place.PARK)result.add(new Choice("fountain","Drink at fountain / Fontana"));
        if(!FireRecoveryLife.closed(t,p.place)&&RetailLife.open(p.place,s.minute))
            for(var item:RetailLife.PRODUCTS)
                if(RetailLife.availableAt(p.place,item)&&t.retailStock.getOrDefault(item.id(),0)>0)
                    result.add(new Choice("buy:"+item.id(),"Buy / Compra "+item.label()+" · €"+item.price()));
        for(var job:CareerLife.offers())if(job.workplace()==p.place){
            if(job.id().equals(p.jobId))result.add(new Choice("work","Work / Lavora · "+job.title()));
            else result.add(new Choice("apply:"+job.id(),"Apply / Candidati · "+job.title()+" (€"+job.wage()+"/shift)"));
        }
        if(RoadPoliceLife.canPay(t,s))result.add(new Choice("road-fine-pay","Pay traffic fines / Paga multe · €"+RoadPoliceLife.view(t).outstanding()));
        for(String kind:VehicleDocumentsLife.KINDS)if(TowServiceLife.canRequest(t,s,kind))result.add(new Choice("tow:"+kind,"Recovery / Carro attrezzi "+kind+" · €"+TowServiceLife.fee(p.place)));
        if(RoadAccidentLife.canTreat(t,s))result.add(new Choice("accident-treatment","Accident treatment / Cura trauma · €"+RoadAccidentLife.TREATMENT_FEE));
        for(var option:VehicleDocumentsLife.options(t,s))result.add(new Choice(option.id(),option.label()));
        for(var option:DrivingSchoolLife.options(t,s))result.add(new Choice(option.id(),option.label()));
        if(p.place==TownLife.Place.SCHOOL)result.add(new Choice("study:engineering","Study engineering / Ingegneria"));
        if(p.place==TownLife.Place.LIBRARY)result.add(new Choice("study:investigation","Study investigation / Investigazione"));
        for(var order:TechnicalWorkLife.orders(t))if(order.place==p.place){
            result.add(new Choice("diagnose:"+order.id,"Inspect / Ispeziona "+order.title));
            result.add(new Choice("repair-order:"+order.id,"Repair / Ripara "+order.title));
        }
        if(p.place==TownLife.Place.WORKSHOP){
            if(p.carPlace==null)result.add(new Choice("car:buy","Buy used car / Auto usata · €180"));
            if(!p.ownsBicycle)result.add(new Choice("bike-buy","Buy bicycle / Bicicletta · €45"));
        }
        for(String kind:LightMotorLife.KINDS){
            var parked=LightMotorLife.parked(t,kind);
            boolean workshop=p.place==TownLife.Place.WORKSHOP&&s.minute>=480&&s.minute<1080;
            if(workshop&&parked==null)result.add(new Choice("light:buy:"+kind,"Buy / Compra "+kind+" · €"+LightMotorLife.price(kind)));
            if(parked!=p.place||TowServiceLife.pending(t,kind))continue;
            if(workshop){
                result.add(new Choice("light:sell:"+kind,"Sell / Vendi "+kind));
                if(LightMotorLife.get(t,kind,"condition")<100)result.add(new Choice("light:repair:"+kind,"Service / Ripara "+kind+" · €10"));
            }
            if(workshop||p.place==TownLife.Place.FUEL_STATION||CityExpansionLife.serviceHub(p.place))
                result.add(new Choice("light:refuel:"+kind,"Refuel / Rifornisci "+kind));
        }
        if(p.ownsBicycle){
            if(p.bicycleParked==null){
                result.add(new Choice(p.cycling?"bike:walk":"bike:cycle",p.cycling?"Walk / Cammina":"Cycle / Pedala"));
                if(TransportLife.hasRack(p.place))result.add(new Choice("bike:park","Park bicycle / Parcheggia bici"));
            }else if(p.bicycleParked==p.place)result.add(new Choice("bike:retrieve","Retrieve bicycle / Ritira bici"));
        }
        if(p.carPlace==p.place&&!TowServiceLife.pending(t,"car")){
            if(p.place==TownLife.Place.WORKSHOP||p.place==TownLife.Place.FUEL_STATION||CityExpansionLife.serviceHub(p.place))
                result.add(new Choice("car:refuel","Refuel / Rifornisci"));
            if(p.place==TownLife.Place.WORKSHOP||CityExpansionLife.serviceHub(p.place))
                result.add(new Choice("car:repair","Service car / Ripara auto"));
            for(var to:MotorLife.neighbors(p.place))
                result.add(new Choice("drive:"+to.name(),"Car journey / Viaggio in auto → "+to.label));
        }
        var bus=BusLife.view(t,s);
        if(bus.available())for(var route:bus.routes())
            result.add(new Choice("bus:"+route.id(),"Bus → "+route.label()+" · "+route.minutes()+" min · €"+bus.fare()));
        return List.copyOf(result);
    }
    View view(TownLife.Town t,WorldState s,Point player){return view(t,s,player,null);}
    View view(TownLife.Town t,WorldState s,Point player,Patrol response){return view(t,s,player,response,null);}
    View view(TownLife.Town t,WorldState s,Point player,Patrol response,TownLife.Place room){return view(t,s,player,response,room,null);}
    View view(TownLife.Town t,WorldState s,Point player,Patrol response,TownLife.Place room,Actor conversation){
        return view(t,s,player,response,room,conversation,Set.of());
    }
    static void selectNearbyActors(List<Actor> actors,Point viewer,Actor conversation,Set<String> retained){
        // Preserve a focused conversation and give existing actors a small
        // hysteresis margin, but never sacrifice nearby pedestrians for far ones.
        actors.sort(Comparator.comparingInt((Actor a)->conversation!=null&&a.id().equals(conversation.id())?0:1)
            .thenComparingDouble(a->Math.max(0,new Point(a.x(),a.z()).distance(viewer)-(retained.contains(a.id())?8:0)))
            .thenComparing(Actor::id));
        if(actors.size()>96)actors.subList(96,actors.size()).clear();
    }
    View view(TownLife.Town t,WorldState s,Point player,Patrol response,TownLife.Place room,Actor conversation,Set<String> retained){
        var p=t.player;
        boolean confined=JusticeLife.confined(t),rebirth=RebirthLife.active(t);
        var linked=RebirthLife.child(t);
        boolean linkedHome=rebirth&&GeoLife.atHome(linked);
        if(rebirth){
            room=linked!=null&&linked.alive&&linked.travelRemaining==0&&(linkedHome||room==linked.place&&hasInterior(linked.place))?linked.place:null;
            if(!GeoLife.canWalk(t,s)||(!RebirthLife.linkedAdult(t,linked)&&point(p.place).distance(player)>24))player=point(p.place);
        }
        if(confined){room=GeoCustody.prison(t,s)?JusticeLife.PRISON_DISTRICT:TownLife.Place.OFFICE;player=point(room);linkedHome=false;}
        final Point viewer=player;
        var talking=rebirth&&RebirthLife.linkedAdult(t,linked)?Set.<TownLife.Citizen>of():new HashSet<>(rebirth?RebirthLife.visible(t):PlayerLife.visible(t));
        var nearby=new ArrayList<Actor>();var traffic=new LinkedHashMap<String,TrafficCar>();int population=0,commuting=0;
        var emsPatient=PedestrianEmergencyLife.patient(t);
        var squareGuests=room==null?squareGuests(t,s):Map.<String,CafeSeat>of();
        var waiter=terraceWaiter(t,s);
        var loaders=new HashMap<String,Actor>();
        for(var source:RestaurantSupplyLife.SOURCES){var loader=restaurantLoader(t,s,source);if(loader!=null)loaders.put(loader.id(),loader);}
        for(var c:t.people.values()){
            if(!c.alive){
                if(PedestrianImpactLife.fallen(t,s,c)&&c!=linked){var at=new Point(NpcTransportLife.displacedX(t,c),NpcTransportLife.displacedZ(t,c));if(at.distance(player)<=220)nearby.add(new Actor(c.id,at.x,at.z,"DECEASED",false,"FALLEN",0,"","",GameSession.appearanceStage(c)));}
                continue;
            }
            population++;
            if(c==linked)continue;
            if(c.travelRemaining>0)commuting++;
            if(room!=null)continue;
            if(RestaurantSupplyLife.assigned(t,c,s)){
                var loader=loaders.get(c.id);
                if(loader!=null&&new Point(loader.x(),loader.z()).distance(player)<=220)nearby.add(loader);
                continue;
            }
            if(waiter!=null&&c.id.equals(waiter.id())){
                if(new Point(waiter.x(),waiter.z()).distance(player)<=220)nearby.add(waiter);
                continue;
            }
            // Stationary residents cannot render or drive near a distant anchor.
            if(c.travelRemaining==0&&!PedestrianImpactLife.fallen(t,s,c)&&!NpcTransportLife.displaced(t,c,s)
                    &&point(c.place).distance(player)>260)continue;
            if(NpcTransportLife.mode(t,c)==NpcTransportLife.BUS&&NpcTransportLife.get(t,c,"fleet-bus")>0)continue;
            var vehicle=movingVehicle(t,c);
            if(vehicle!=null){if(new Point(vehicle.x,vehicle.z).distance(player)<=160)traffic.putIfAbsent(vehicle.id,vehicle);continue;}
            boolean fallen=PedestrianImpactLife.fallen(t,s,c)||PedestrianEmergencyLife.waiting(t,c);
            if(emsPatient==c&&PedestrianEmergencyLife.transporting(t))continue;
            boolean displaced=NpcTransportLife.displaced(t,c,s);
            if(!fallen&&!displaced&&!outdoor(c))continue;
            Point at=(fallen||displaced)?new Point(NpcTransportLife.displacedX(t,c),NpcTransportLife.displacedZ(t,c)):leisurePosition(c,s);
            boolean talkable=!fallen&&(rebirth&&RebirthLife.linkedAdult(t,linked)?GeoLife.canGeoStreetTalk(t,s,c):talking.contains(c)&&(!rebirth||GeoLife.canTalk(t,c)));
            var seat=fallen||displaced?null:squareGuests.get(c.id);
            if(seat!=null){
                if(seat.point().distance(player)<=220)nearby.add(new Actor(c.id,seat.point().x(),seat.point().z(),c.activity,talkable,"TERRACE_SIT",seat.heading(),GameSession.workVisual(c),GameSession.outfitVisual(c),GameSession.appearanceStage(c)));
                continue;
            }
            if(room==null&&conversation!=null&&c.id.equals(conversation.id())&&talkable&&!displaced){
                var anchor=new Point(conversation.x(),conversation.z());
                if(freeSpace.clear(anchor,.35))at=anchor;
            }
            if(at.distance(player)<=220)nearby.add(new Actor(c.id,at.x,at.z,c.activity,talkable,fallen?"FALLEN":"STAND",0,GameSession.workVisual(c),GameSession.outfitVisual(c),GameSession.appearanceStage(c)));
        }
        for(int id:MunicipalBusFleetLife.IDS){
            if(!MunicipalBusFleetLife.owned(t,id)||MunicipalBusFleetLife.get(t,id,"end")==0)continue;
            var a=MunicipalBusFleetLife.from(t,id);var b=MunicipalBusFleetLife.to(t,id);
            var route=motorRoute(a,b);if(route==null)continue;
            double fraction=Math.max(0,Math.min(1,(MunicipalBusFleetLife.now(s)-MunicipalBusFleetLife.get(t,id,"start"))
                /(double)Math.max(1,MunicipalBusFleetLife.get(t,id,"end")-MunicipalBusFleetLife.get(t,id,"start"))));
            var at=route.at(fraction);var before=route.at(Math.max(0,fraction-.005));var after=route.at(Math.min(1,fraction+.005));
            if(at.distance(player)<=200){
                String name="municipal-bus-"+id;
                traffic.put(name,new TrafficCar(name,at.x,at.z,Math.atan2(-(after.x-before.x),-(after.z-before.z)),
                    "BUS",MunicipalBusFleetLife.get(t,id,"condition"),name+":"+MunicipalBusFleetLife.get(t,id,"start"),
                    route.points(),fraction*route.meters(),"LA BUS"+id));
            }
        }
        for(var source:RestaurantSupplyLife.SOURCES){
            var delivery=restaurantDeliveryVehicle(t,s,source);
            if(delivery!=null&&new Point(delivery.x(),delivery.z()).distance(player)<=220)traffic.put(delivery.id(),delivery);
        }
        var fire=fireVehicle(t,s);
        if(fire!=null&&new Point(fire.x(),fire.z()).distance(player)<=220)traffic.put(fire.id(),fire);
        var ambulance=ambulanceVehicle(t,s);
        if(ambulance!=null&&new Point(ambulance.x(),ambulance.z()).distance(player)<=220)traffic.put(ambulance.id(),ambulance);
        var parked=room==null?parkedResidents(t,player):List.<CivilianCar>of();
        var selectedCivilian=parked.isEmpty()||VehicleTheftLife.active(t)?null:parked.getFirst();
        for(var car:parked){
            if(selectedCivilian!=null&&selectedCivilian.id().equals(car.id()))continue;
            var owner=t.people.get(PopulationGenerator.residentId(car.ownerIndex()));
            int condition=owner==null||NpcTransportLife.get(t,owner,"initialized")==0?80:NpcTransportLife.get(t,owner,"condition");
            traffic.putIfAbsent(car.id(),new TrafficCar(car.id(),car.x(),car.z(),car.heading(),"CAR",condition,"parked",List.of(),0,car.plate()));
        }
        selectNearbyActors(nearby,viewer,conversation,retained);
        separatePedestrians(nearby,conversation);
        nearby.sort(Comparator.comparingDouble((Actor a)->new Point(a.x,a.z).distance(viewer)).thenComparing(Actor::id));
        var nearest=room==null?nearestEntrance(player,rebirth?linked:null):room;
        boolean canEnter=!confined&&nearServiceEntrance(nearest,player)&&serviceAccessible(t,s,nearest)&&(rebirth?GeoLife.canWalk(t,s)&&(RebirthLife.linkedAdult(t,linked)||RebirthLife.linkedChild(t,linked)&&(nearest==linked.home||nearest==TownLife.Place.SCHOOL&&SchoolCommunityLife.classHours(s))):p.alive&&p.travelRemaining==0);
        var visiblePatrols=new ArrayList<>(patrols(t,s,player));
        if(response!=null){visiblePatrols.removeIf(patrol->patrol.id().equals(response.id()));visiblePatrols.add(0,response);}
        if(visiblePatrols.size()>6)visiblePatrols.subList(6,visiblePatrols.size()).clear();
        var inside=confined?custodyActors(t,s):room==null?List.<Actor>of():linkedHome?GeoLife.household(t,s,this):residential(room)?homeActors(t,s,room):interiorActors(t,room).stream().filter(a->(linked==null||!a.id().equals(linked.id))&&(waiter==null||!a.id().equals(waiter.id()))&&!RestaurantSupplyLife.assigned(t,t.people.get(a.id()),s)).map(a->rebirth?new Actor(a.id(),a.x(),a.z(),a.activity(),GeoLife.canTalk(t,t.people.get(a.id())),a.pose(),a.heading(),a.workVisual(),a.outfitVisual(),a.appearanceStage()):a).toList();
        var workshopBays=room==TownLife.Place.WORKSHOP&&!confined&&StaffingLife.enabled(t)?WorkshopQueueLife.bays(t,s):List.<WorkshopQueueLife.Bay>of();
        if(room==TownLife.Place.WORKSHOP&&!confined)inside=workshopActors(t,inside,workshopBays);
        var visit=IntercomLife.apartment(t,s.day,s.minute);
        boolean privateRoom=room!=null&&(residential(room)||linkedHome);
        var interior=confined?new Interior(GeoCustody.roomId(t,s),GeoCustody.inYard(t,s)?"Piccolini · Exercise yard / Cortile":GeoCustody.prison(t,s)?"Piccolini · Prison cell / Cella":"Police custody / Custodia",point(room).x,point(room).z,inside.size()):room==null?null:new Interior(privateRoom?"HOME":room.name(),privateRoom?(visit!=null&&"VISITING".equals(visit.status())?"Apartment / Appartamento "+visit.unit():"Your home / Casa tua"):room==TownLife.Place.PORTICI?"Tattoo studio / Studio tatuaggi":room.label,point(room).x,point(room).z,inside.size());
        final boolean insideRoom=room!=null;
        var availableActions=new ArrayList<Choice>();
        if(!privateRoom)availableActions.addAll(choices(t,s,player).stream().filter(a->!privateRoom&&(!insideRoom||!outsideAction(a.id()))).toList());
        availableActions.addAll(homeChoices(t,s,player,room));
        availableActions.addAll(enterpriseChoices(t,s,player,room));
        var commerce=GeoCommerce.view(t,s,this,player,room);
        availableActions.addAll(commerce.actions());
        var property=GeoProperty.view(t,s,this,player,room);
        availableActions.addAll(property.actions());
        if(rebirth){availableActions.clear();availableActions.addAll(GeoLocalActions.filter(GeoLife.choices(t,s,this),room,privateRoom,room!=null&&point(room).distance(player)<=12));}
        if(confined){availableActions.clear();availableActions.addAll(GeoCustody.choices(t,s));}
        availableActions.addAll(GeoLocalActions.extras(t,s,room,privateRoom,room!=null&&point(room).distance(player)<=12,room==null&&GeoLocalActions.encounter(t,s,nearby.subList(0,Math.min(96,nearby.size())),player)));
        if(room==null&&!confined){availableActions.addAll(GeoGarage.choices(t,s,this,viewer));availableActions.addAll(GeoResidentialParking.choices(t,s,this,viewer));}
        if(privateRoom){
            var garageCenter=GeoGarage.center(t,this);
            if(garageCenter!=null&&!GeoGarage.parked(t,garageCenter))
                availableActions.removeIf(a->a.id().startsWith("local-garage-install-")||a.id().equals("local-garage-finish"));
        }
        if(room==null&&!confined&&cafeSeats.stream().anyMatch(seat->seat.approach().distance(viewer)<.62))
            availableActions.addAll(GeoTerraceService.choices(t,s,nearFreeTerraceSeatId(t,s,viewer)));
        return new View(s.day,s.minute,population,commuting,(room==null?nearby.subList(0,Math.min(96,nearby.size())):inside).stream().map(a->a.withAppearance(t)).toList(),
            district(p.place),district(nearest),canEnter,rebirth?linked!=null&&linked.alive:p.alive,confined,rebirth,linked!=null?linked.money:p.money,linked!=null?linked.hunger:p.hunger,linked!=null?linked.thirst:p.thirst,linked!=null?linked.health:p.health,linked!=null?linked.fatigue:p.fatigue,linked!=null?RebirthLife.hygiene(t,linked):p.hygiene,
            p.carPlace==null?null:p.carPlace.name(),p.cycling,p.carPlace==null||ResidentialParkingLife.stored(t)?null:district(p.carPlace),
            p.bicycleParked==null?null:district(p.bicycleParked),p.carFuel,p.carCondition,p.jobId,List.copyOf(availableActions),GeoLocalActions.inventory(t),GeoGroceryBag.view(t),GeoLocalActions.marks(t),selectedCivilian,room==null?parkedBus(t,player):null,room==null?parkedTruck(t,player):null,room==null?parkedScooter(t,player):null,room==null?parkedMotorcycle(t,player):null,room==null?ownedLight(t,player,"scooter"):null,room==null?ownedLight(t,player,"motorcycle"):null,p.carPlace==null?"":VehicleRegistrationLife.personal(t,"car"),DrivingSchoolLife.view(t),RoadPoliceLife.view(t),VehicleDocumentsLife.view(t,s),RoadAccidentLife.view(t),TowServiceLife.view(t,s),AmbulanceLife.view(t,s),FireServiceLife.view(t,s),FireRecoveryLife.view(t),FireHousingLife.view(t),HomeInsuranceLife.view(t,s),HouseholdInsuranceLife.view(t,s),BusinessInsuranceLife.view(t,s),BusinessSolvencyLife.view(t),BusinessCreditLife.view(t),BusinessOwnershipLife.view(t),FireDutyLife.view(t,s),room==null?fireVisual(t,s):null,JusticeLife.view(t,s),JusticeLife.thefts(t),room==null?List.copyOf(visiblePatrols):List.of(),room==null?traffic.values().stream().sorted(Comparator.comparingInt((TrafficCar v)->Set.of("AMBULANCE","FIRE").contains(v.kind())?0:1).thenComparingDouble(v->new Point(v.x,v.z).distance(viewer))).limit(32).toList():List.of(),interior,weather(s),phone(t,s),!rebirth&&room==TownLife.Place.WORKSHOP?BusinessLife.status(t,s.day):null,GeoLife.view(t,s),GeoWork.view(t,s),room==TownLife.Place.OFFICE&&!privateRoom?GeoOffice.remarks(t,s,inside):List.of(),commerce,property,GeoProperty.scenery(t,s,this,player,room),room==null?nearbyEntrances(player):List.of(),CommercialPropertyLife.view(t,s.day),ResidentialDevelopmentLife.view(t),IndustrialExpansionLife.view(t),InfrastructureDevelopmentLife.view(t),TransportDevelopmentLife.view(t),MunicipalBusFleetLife.view(t,s),RegionalRailLife.view(t,s),PedestrianImpactLife.serial(t),linked==null||!PedestrianEmergencyLife.waiting(t,linked)?"NONE":emsPatient==linked&&PedestrianEmergencyLife.transporting(t)?"TRANSPORTING":"WAITING",ResidentialParkingLife.stored(t)?null:VehicleParkingLife.view(t),VehicleDamageLife.view(t,VehicleDamageLife.own(t)),linked!=null&&linked.alive?district(linked.home):p.ownsHouse?district(HousingLife.HOUSE_DISTRICT):HousingLife.active(p,s.day,s.minute)?district(HousingLife.DISTRICT):null,GeoLife.householdStatus(t),workshopBays,room==TownLife.Place.WORKSHOP&&!confined?WorkshopBusinessLife.view(t):null);
    }
}
