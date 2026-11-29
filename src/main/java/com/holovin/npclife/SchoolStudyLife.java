package com.holovin.npclife;

import java.util.List;

/** Daily homework and grades shared between autonomous pupils and the player. */
final class SchoolStudyLife {
    private SchoolStudyLife(){}
    record Question(String subject,String skill,String text,List<String> options,int correct){}
    record View(boolean pending,boolean canAnswer,String subject,String question,List<String> options,int completed,int missed,double average,int lastGrade){}
    private static int get(TownLife.Town t,TownLife.Citizen c,String f){return t.industryStocks.getOrDefault("school-study:"+c.id+":"+f,0);}
    private static void set(TownLife.Town t,TownLife.Citizen c,String f,int n){t.industryStocks.put("school-study:"+c.id+":"+f,n);}
    private static boolean pupil(TownLife.Citizen c){return c!=null&&c.alive&&c.age>=6&&c.age<18&&c.generationIndex>0;}
    private static boolean pending(TownLife.Town t,TownLife.Citizen c){return get(t,c,"assigned")>get(t,c,"answered");}
    static Question question(TownLife.Town t,TownLife.Citizen c){
        int day=get(t,c,"assigned"),age=get(t,c,"level");
        int n=Math.floorMod(c.personalSeed+day*17L,7)+2;
        int m=Math.floorMod(c.personalSeed+day*13L,5)+2;
        int type=Math.floorMod(day,4);
        return switch(type){
            case 0 -> {
                int result=age<11?n+m:n*m;
                yield new Question("Mathematics / Matematica","technical",n+(age<11?" + ":" × ")+m+" = ?",List.of(""+(result-1),""+result,""+(result+2)),1);
            }
            case 1 -> new Question("Science / Scienze","academic","Which organ pumps blood? / Quale organo pompa il sangue?",List.of("Heart / Cuore","Lung / Polmone","Stomach / Stomaco"),0);
            case 2 -> new Question("Civics / Educazione civica","social","What helps resolve a disagreement? / Cosa aiuta a risolvere un disaccordo?",List.of("Threats / Minacce","Ignoring everyone / Ignorare tutti","Listening / Ascoltare"),2);
            default -> {
                int price=n+2,quantity=m,cost=price*quantity;
                yield new Question("Economics / Economia","commerce",quantity+" × €"+price+" = ?",List.of("€"+cost,"€"+(cost+price),"€"+(cost-1)),0);
            }
        };
    }
    static void assign(TownLife.Town t,WorldState s,TownLife.Citizen c){
        if(get(t,c,"assigned")>=s.day)return;
        if(pending(t,c)){set(t,c,"missed",get(t,c,"missed")+1);set(t,c,"answered",get(t,c,"assigned"));}
        set(t,c,"assigned",s.day);set(t,c,"level",c.age);
        var q=question(t,c);EducationLife.learn(t,c,q.skill(),EducationLife.aptitude(c,q.skill())>=4?2:1);
    }
    private static boolean canAnswer(TownLife.Town t,WorldState s,TownLife.Citizen c){
        return pupil(c)&&pending(t,c)&&HomeRoutineLife.atHome(c)&&RebirthLife.awakePresent(c)
            &&!EmploymentLife.sick(c,s.day)&&c.fatigue<85;
    }
    static View view(TownLife.Town t,WorldState s,TownLife.Citizen c){
        if(c==null)return new View(false,false,"","",List.of(),0,0,0,0);
        int completed=get(t,c,"completed");boolean p=pupil(c)&&pending(t,c);
        var q=p?question(t,c):null;
        return new View(p,canAnswer(t,s,c),p?q.subject():"",p?q.text():"",p?q.options():List.of(),
            completed,get(t,c,"missed"),completed==0?0:(double)get(t,c,"grade-total")/completed,get(t,c,"last-grade"));
    }
    private static void finish(TownLife.Town t,TownLife.Citizen c,int grade){
        set(t,c,"answered",get(t,c,"assigned"));set(t,c,"completed",get(t,c,"completed")+1);
        set(t,c,"grade-total",Math.addExact(get(t,c,"grade-total"),grade));set(t,c,"last-grade",grade);
        if(grade>=6)EducationLife.learn(t,c,question(t,c).skill(),1);
        c.fatigue=Math.min(100,c.fatigue+2);
    }
    static String answer(TownLife.Town t,WorldState s,int answer){
        var c=RebirthLife.child(t);
        if(!RebirthLife.linkedChild(t,c)||!canAnswer(t,s,c)||answer<0||answer>=3)throw new IllegalArgumentException("Homework unavailable / Compiti non disponibili.");
        int grade=answer==question(t,c).correct()?10:4;
        finish(t,c,grade);
        return "Grade: "+grade+"/10 / Voto: "+grade+"/10";
    }
    static void tick(TownLife.Town t,WorldState s){
        if(s.minute!=1020)return;
        for(var c:t.people.values()){
            if(!canAnswer(t,s,c)||RebirthLife.linkedChild(t,c))continue;
            int ability=EducationLife.get(t,c,question(t,c).skill());
            int effort=EducationLife.aptitude(c,question(t,c).skill())+c.carefulness/25;
            int grade=Math.max(4,Math.min(10,4+effort/2+ability/35+Math.floorMod(c.personalSeed+s.day,3)));
            finish(t,c,grade);
        }
    }
}
