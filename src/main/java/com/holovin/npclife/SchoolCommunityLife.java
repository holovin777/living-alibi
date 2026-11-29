package com.holovin.npclife;
import java.util.*;

/** Bounded peer activities, shared by NPC children and the linked child. */
final class SchoolCommunityLife {
    private SchoolCommunityLife(){}
    record Friend(String name,int affinity){}
    record View(boolean vacation,boolean canGo,boolean canStudy,boolean canSocialize,boolean canPlay,List<Friend> friends,SchoolStudyLife.View studies){}
    static boolean vacation(int day){
        int d=CalendarLife.dayOfYear(day);
        return d>=95&&d<=190||d>=295&&d<=312;
    }
    static boolean classHours(WorldState s){return !vacation(s.day)&&(s.day-1)%7<5&&s.minute>=480&&s.minute<780;}
    private static boolean pupil(TownLife.Citizen c){
        return c!=null&&c.generationIndex>0&&c.age>=6&&c.age<18&&RebirthLife.awakePresent(c);
    }
    private static boolean sameGroup(TownLife.Citizen a,TownLife.Citizen b){return Math.abs(a.age-b.age)<=3;}
    private static String key(TownLife.Citizen c){return "school-community:"+c.id+":last";}
    private static int stamp(WorldState s){return s.day*2+(s.minute>=780?1:0);}
    private static boolean meeting(TownLife.Citizen c,WorldState s){
        return pupil(c)&&(c.place==TownLife.Place.SCHOOL&&classHours(s)&&s.minute>=630&&s.minute<720||c.place==TownLife.Place.PARK&&s.minute>=840&&s.minute<1140);
    }
    private static boolean peer(TownLife.Citizen a,TownLife.Citizen b,WorldState s){
        return a!=b&&meeting(a,s)&&meeting(b,s)&&a.place==b.place&&sameGroup(a,b);
    }
    private static boolean interact(TownLife.Town t,WorldState s,TownLife.Citizen a,TownLife.Citizen b){
        if(!peer(a,b,s)||t.industryStocks.getOrDefault(key(a),0)==stamp(s)||t.industryStocks.getOrDefault(key(b),0)==stamp(s))return false;
        var r=t.peerRelationships.computeIfAbsent(SocialNetwork.key(a.id,b.id),k->new SocialLife.Relationship(a.id,b.id));
        r.affinity=Math.min(100,r.affinity+2);r.trust=Math.min(100,r.trust+1);r.encounters++;r.conversations++;
        EducationLife.learn(t,a,"social",1);EducationLife.learn(t,b,"social",1);
        t.industryStocks.put(key(a),stamp(s));t.industryStocks.put(key(b),stamp(s));return true;
    }
    static void tick(TownLife.Town t,WorldState s){
        SchoolStudyLife.tick(t,s);
        YouthClubLife.tick(t,s);
        if(s.minute!=660&&s.minute!=960)return;
        var groups=new HashMap<String,List<TownLife.Citizen>>();
        for(var c:t.people.values())if(meeting(c,s)&&!RebirthLife.linkedChild(t,c))
            groups.computeIfAbsent(c.place.name()+":"+(c.age/3),k->new ArrayList<>()).add(c);
        for(var list:groups.values()){
            Collections.shuffle(list,new Random(s.day*31L+s.minute+list.size()));
            for(int i=1;i<list.size();i+=2)interact(t,s,list.get(i-1),list.get(i));
        }
    }
    static boolean lesson(TownLife.Town t,WorldState s,TownLife.Citizen c){
        if(!pupil(c)||c.place!=TownLife.Place.SCHOOL||!classHours(s)||EducationLife.get(t,c,"last-school")>=s.day)return false;
        int funds=t.employerFunds.getOrDefault("school",0);
        if(funds<1)return false;
        t.employerFunds.put("school",funds-1);t.employerFunds.merge(EducationLife.SCHOOL_SERVICE,1,Math::addExact);
        EducationLife.set(t,c,"last-school",s.day);
        EducationLife.set(t,c,"school-days",EducationLife.get(t,c,"school-days")+1);
        EducationLife.set(t,EducationLife.LESSONS,EducationLife.get(t,EducationLife.LESSONS)+1);
        SchoolStudyLife.assign(t,s,c);
        return true;
    }
    static View view(TownLife.Town t,WorldState s,TownLife.Citizen c){
        if(c==null||c.age<6||c.age>=18)return new View(vacation(s.day),false,false,false,false,List.of(),SchoolStudyLife.view(t,s,c));
        var friends=new ArrayList<Friend>();
        boolean available=false;
        for(var b:t.people.values()){
            if(b==c||!b.alive||b.age<6||b.age>=18)continue;
            var r=t.peerRelationships.get(SocialNetwork.key(c.id,b.id));
            if(r!=null&&r.conversations>0&&r.affinity>=50)friends.add(new Friend(b.name,r.affinity));
            if(peer(c,b,s)&&t.industryStocks.getOrDefault(key(b),0)!=stamp(s))available=true;
        }
        friends.sort(Comparator.comparingInt(Friend::affinity).reversed().thenComparing(Friend::name));
        boolean free=pupil(c)&&!EmploymentLife.sick(c,s.day);
        boolean socialize=free&&available&&t.industryStocks.getOrDefault(key(c),0)!=stamp(s);
        return new View(vacation(s.day),free&&classHours(s)&&c.place!=TownLife.Place.SCHOOL,
            free&&classHours(s)&&c.place==TownLife.Place.SCHOOL&&EducationLife.get(t,c,"last-school")<s.day&&t.employerFunds.getOrDefault("school",0)>0,
            socialize&&c.place==TownLife.Place.SCHOOL,socialize&&c.place==TownLife.Place.PARK,
            List.copyOf(friends.subList(0,Math.min(8,friends.size()))),SchoolStudyLife.view(t,s,c));
    }
    static String playerActivity(TownLife.Town t,WorldState s,String action){
        var c=RebirthLife.child(t);var v=view(t,s,c);
        if(!RebirthLife.linkedChild(t,c))throw new IllegalArgumentException("Childhood activity unavailable.");
        if(action.equals("rebirth-school-lesson")){
            if(!v.canStudy()||!lesson(t,s,c))throw new IllegalArgumentException("Lesson unavailable / Lezione non disponibile.");
            return "Lesson completed / Lezione completata.";
        }
        if(!(action.equals("rebirth-school-friends")&&v.canSocialize()||action.equals("rebirth-park-play")&&v.canPlay()))
            throw new IllegalArgumentException("No available playmates / Nessun compagno disponibile.");
        for(var b:t.people.values())if(interact(t,s,c,b))return "Spent time with "+b.name+" / Hai passato del tempo con "+b.name;
        throw new IllegalArgumentException("No available playmates.");
    }
}
