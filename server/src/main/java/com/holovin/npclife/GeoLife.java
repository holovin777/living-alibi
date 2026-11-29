package com.holovin.npclife;
import java.util.*;

/** An adapter for the original linked life, not a second playable identity. */
final class GeoLife {
    record View(String phase,String name,int age,String activity,int savings,int maxWaitDays,
                int schoolDays,boolean graduated,String parentA,String parentB,boolean canWalk,int radius,List<GenealogyLife.Relative> familyTree,ChildhoodLife.View upbringing,ChildSearchLife.View childSearch,PassportLife.View passport,ConvictionLife.View conviction,PsychologyLife.View psychology,SubstanceLife.View substance,ClinicalLife.View clinical,AthleticsLife.View athletics,CultureLife.View culture,ChildProtectionLife.FamilyScene familyScene,SchoolCommunityLife.View schoolLife,YouthClubLife.View youthLife,TeenLife.View teenLife,boolean livingWithParents,List<ParentingLife.Notice> parenting){}
    static View view(TownLife.Town t,WorldState s){
        int phase=RebirthLife.phase(t);var c=RebirthLife.child(t);
        var a=c==null?null:DemographyLife.byIndex(t,DemographyLife.get(t,c,"parent-a"));
        var b=c==null?null:DemographyLife.byIndex(t,DemographyLife.get(t,c,"parent-b"));
        return new View(switch(phase){case RebirthLife.CHOICE->"CHOICE";case RebirthLife.CHILDHOOD->"CHILDHOOD";case RebirthLife.LINKED_ADULT->"LINKED_ADULT";default->"ADULT";},
            c==null?null:c.name,c==null?0:c.age,c==null?"":c.activity,c==null?t.player.money:c.money,RebirthLife.maxWaitDays(t),
            c==null?0:EducationLife.get(t,c,"school-days"),c!=null&&EducationLife.get(t,c,"graduate")>0,a==null?null:a.name,b==null?null:b.name,canWalk(t,s),c!=null&&RebirthLife.linkedAdult(t,c)?0:24,GenealogyLife.relatives(t,c),ChildhoodLife.view(t,c),ChildSearchLife.view(t,c,s),PassportLife.view(t,s),ConvictionLife.view(t,c),PsychologyLife.view(t,c),SubstanceLife.view(t,c,s),ClinicalLife.view(t,c,s),AthleticsLife.view(t,c,s),CultureLife.view(t,c),ChildProtectionLife.scene(t,s,c),SchoolCommunityLife.view(t,s,c),YouthClubLife.view(t,s,c),TeenLife.view(t,s,c),ParentingLife.livingWithParents(t,c),ParentingLife.view(t,c));
    }
    static List<GeoProjection.Choice> choices(TownLife.Town t,WorldState s,GeoProjection map){
        var result=new ArrayList<GeoProjection.Choice>();
        if(!RebirthLife.active(t))return result;
        if(JusticeLife.confined(t)){add(result,"custody-wait","Wait in custody / Attendi in custodia");return List.copyOf(result);}
        var life=view(t,s);var c=RebirthLife.child(t);
        if(life.phase().equals("CHOICE")){
            if(RebirthLife.returnPending(t)){
                add(result,"rebirth-return","Continue next life / Continua la prossima vita");
                return List.copyOf(result);
            }
            if(FirstLifeChoice.pending(t)){
                add(result,"rebirth-first-boy","Male / Maschio");
                add(result,"rebirth-first-girl","Female / Femmina");
                return List.copyOf(result);
            }
            if(RebirthLife.randomBirth(t)){
                add(result,"rebirth-birth-now","Be born now / Nasci ora");

                return List.copyOf(result);
            }
            for(var f:RebirthLife.families(t,s.day))add(result,"rebirth-family-"+f.first()+"-"+f.second(),familyLabel(f));
            add(result,"rebirth-wait","Wait 1 day / Attendi un giorno");
            add(result,"rebirth-adult","Start as a new adult / Inizia adulto");
            return List.copyOf(result);
        }
        if(c==null||!c.alive)return List.of();
        if(NpcJusticeLife.confined(t,c,s))return List.of();
        if(RebirthLife.canWake(t,s))add(result,"rebirth-wake","Wake up / Svegliati");
        if(RebirthLife.awakePresent(c)){
            if(c.age>=6){
                for(var art:CultureLife.Art.values())if(CultureLife.canPractice(t,c,s,art))
                    add(result,"rebirth-culture-practice-"+art.name(),"Creative practice / Laboratorio: "+art.label);
                for(var art:CultureLife.Art.values())if(CultureLife.canCreate(t,c,s,art))
                    add(result,"rebirth-culture-create-"+art.name(),"Create work / Crea opera: "+art.label);
                for(var art:CultureLife.Art.values())if(CultureLife.canExhibit(t,c,s,art))
                    add(result,"rebirth-culture-exhibit-"+art.name(),"Offer work / Esponi opera: "+art.label);
                for(var art:CultureLife.Art.values())if(CultureLife.canWithdraw(t,c,art))
                    add(result,"rebirth-culture-withdraw-"+art.name(),"Withdraw offer / Ritira opera: "+art.label);
            }
            if(c.age>=6){
                if(AthleticsLife.club(t,c)==null)for(var sport:AthleticsLife.Sport.values()){
                    if(AthleticsLife.canJoin(t,c,s,sport))add(result,"rebirth-athletics-join-"+sport.name(),"Join club / Iscriviti: "+sport.label);
                }else{
                    add(result,"rebirth-athletics-leave","Leave sports club / Lascia il club");
                    if(AthleticsLife.canTrain(t,c,s))add(result,"rebirth-athletics-train","Club training / Allenamento");
                    if(AthleticsLife.canEnter(t,c,s))add(result,"rebirth-athletics-enter","Enter competition / Iscriviti alla gara");
                    if(AthleticsLife.canCoach(t,c,s))add(result,"rebirth-athletics-coach","Qualify as coach / Qualifica allenatore");
                }
            }
            if(c.age>=18&&ClinicalLife.canRequest(t,c,s))for(var specialty:ClinicalLife.Specialty.values())
                add(result,"rebirth-clinical-request-"+specialty.name(),"Medical appointment / Visita: "+specialty.label);
            if(c.age>=18&&c.place==TownLife.Place.CLINIC&&SubstanceLife.canSupport(t,c,s))
                add(result,"rebirth-substance-support","Seek addiction support / Chiedi aiuto");
            if(c.age>=18)for(var substance:SubstanceLife.Kind.values())if(SubstanceLife.canConsume(t,c,s,substance))
                add(result,"rebirth-substance-use-"+substance.name(),"Simulate exposure (health risk) / Esposizione: "+substance.label);
        }
        if(c.age>=13&&RebirthLife.awakePresent(c)){
            for(var belief:ConvictionLife.Belief.values())if(belief!=ConvictionLife.Belief.UNDECIDED&&belief!=ConvictionLife.belief(t,c))
                add(result,"rebirth-conviction-"+belief.name(),"Belief / Convinzione: "+belief.label);
            if(ConvictionLife.canReflect(t,c,s))add(result,"rebirth-conviction-reflect","Quiet reflection / Riflessione · 15 min");
        }
        if(life.phase().equals("CHILDHOOD")){
            if(ChildhoodPrologue.active(t,c)){
                add(result,"rebirth-prologue-step","Grow up / Cresci");
                if(c.travelRemaining==0)add(result,"rebirth-skip-adult","Become eighteen / Passa a 18 anni");
                if(c.age>=6&&ChildProtectionLife.canPlay(t,c))add(result,"rebirth-child-toys","Play with toys / Gioca con i giocattoli");
                if(ChildProtectionLife.birthday(t,s,c))add(result,"rebirth-child-birthday","Celebrate birthday / Festeggia il compleanno");
                if(c.age<6)add(result,"rebirth-skip-infancy","Start walking (age six) / Inizia a camminare (6 anni)");
                for(var action:Optional.ofNullable(EarlyChildhoodLife.view(t)).map(EarlyChildhoodLife.View::actions).orElse(List.of())){
                    String label=switch(action){case "rest"->"Rest / Riposa";case "call"->"Call a parent / Chiama un genitore";default->"Play / Gioca";};
                    add(result,"rebirth-early-"+action,label);
                }
                if(c.age<6)return List.copyOf(result);
            }
            if(!ChildhoodPrologue.active(t,c)&&life.maxWaitDays()>0)add(result,"rebirth-wait","Advance 1 day / Avanza un giorno");
            if(!ChildhoodPrologue.active(t,c)&&life.maxWaitDays()>1)add(result,"rebirth-wait-fast","Advance up to "+life.maxWaitDays()+" days / Avanza fino a "+life.maxWaitDays()+" giorni");
            int extended=RebirthLife.extendedWaitDays(t);
            if(!ChildhoodPrologue.active(t,c)&&extended>0)add(result,"rebirth-wait-extended","Grow up: up to "+extended+" days / Cresci: fino a "+extended+" giorni");
            if(c.age>=18&&life.graduated())add(result,"rebirth-continue","Continue adult life / Vita adulta");
            var teen=life.teenLife();
            if(teen.canChore())add(result,"rebirth-teen-chore","Help at home / Aiuta in casa");
            if(teen.canStart())add(result,"rebirth-teen-shift","Start library shift / Inizia il turno in biblioteca");
            if(teen.active())add(result,"rebirth-teen-cancel","Stop shift / Interrompi il turno");
            if(c.age>=13&&GeoLife.atHome(c))for(var path:TeenLife.Path.values())
                if(!path.name().equals(teen.path()))add(result,"rebirth-teen-path-"+path.name(),path.label);
            var youth=life.youthLife();
            if(youth.canJoin())add(result,"rebirth-youth-join","Join coding club / Iscriviti al club di programmazione");
            if(youth.canTrain())add(result,"rebirth-youth-train","Practice coding / Esercitati a programmare");
            if(youth.member())add(result,"rebirth-youth-leave","Leave coding club / Lascia il club di programmazione");
            for(var guest:youth.invitable())add(result,"rebirth-youth-invite-"+guest.id(),"Invite "+guest.name()+" / Invita "+guest.name());
            if(youth.canPlay())add(result,"rebirth-youth-play","Play with your guest / Gioca con il tuo ospite");
            var school=life.schoolLife();
            if(school.canGo())add(result,"rebirth-school-go","Go to school / Vai a scuola");
            if(school.canStudy())add(result,"rebirth-school-lesson","Attend a lesson / Segui una lezione");
            if(school.studies().canAnswer())for(int i=0;i<school.studies().options().size();i++)add(result,"rebirth-homework-answer-"+i,school.studies().options().get(i));
            if(school.canSocialize())add(result,"rebirth-school-friends","Talk to classmates / Parla con i compagni");
            if(school.canPlay())add(result,"rebirth-park-play","Play with other children / Gioca con gli altri bambini");
            var child=RebirthLife.childOptions(t,s.day,s.minute);
            if(child!=null){
                add(result,"rebirth-child-hour","Advance 1 hour / Avanza un'ora");
                for(String subject:EducationLife.SUBJECTS)add(result,"rebirth-focus-"+subject,"School focus / Studio: "+subject);
                add(result,"rebirth-focus-balanced","Balanced studies / Studio equilibrato");
                if(child.allowanceAvailable()>0)add(result,"rebirth-allowance","Ask allowance / Paghetta");
                for(var hobby:child.hobbies())add(result,"rebirth-hobby-"+hobby.id(),hobby.label());
                for(String id:child.destinations())add(result,"rebirth-child-travel-"+id,"Outing / Passeggiata → "+TownLife.Place.valueOf(id).label);
                if(child.outing())add(result,"rebirth-child-home","Return home / Torna a casa");
            }
        }else{
            if(GeoLife.atHome(c))for(var notice:life.parenting()){
                if(notice.canAccept())add(result,"rebirth-parent:accept:"+notice.parentId(),"Accept request from "+notice.parentName()+" / Accetta la richiesta di "+notice.parentName());
                add(result,"rebirth-parent:decline:"+notice.parentId(),"Decline request from "+notice.parentName()+" / Rifiuta la richiesta di "+notice.parentName());
            }
            add(result,"rebirth-wait-hour","Advance 1 hour / Avanza un'ora");
            add(result,"rebirth-wait-adult-day","Advance 1 day / Avanza un giorno");
            if(RebirthLife.partner(t,c)!=null)add(result,"rebirth-separate","End partnership / Termina la relazione");
            if(ElectionLife.atComune(c,s.minute)){
                if(CorruptionLife.canMisconduct(t,c,s))add(result,"rebirth-corruption-offense","Abuse public office (crime) / Abuso d’ufficio (reato)");
                if(CorruptionLife.canAudit(t,c,s))add(result,"rebirth-corruption-audit","Investigate budget discrepancy / Indaga sul bilancio");
                if(ElectionLife.campaign(t,s.day)){
                    if(!ElectionLife.valid(t,4)&&!ElectionLife.registered(t))for(int plan=1;plan<=3;plan++)
                        add(result,"rebirth-election-register-"+plan,"Run for mayor / Candidati · "+ElectionLife.label(plan));
                    if(!ElectionLife.voted(t)&&ElectionLife.get(t,ElectionLife.RESIDENT_VOTER)==0)for(var candidate:ElectionLife.report(t,s.day).candidates())
                        add(result,"rebirth-election-vote-"+candidate.slot(),"Vote / Vota "+candidate.name()+" · "+candidate.programme());
                }
                if(ElectionLife.playerMayor(t))for(int plan=0;plan<=3;plan++)
                    add(result,"rebirth-election-policy-"+plan,"Municipal budget / Bilancio · "+ElectionLife.label(plan));
            }
            var adult=RebirthLife.adultOptions(t,s.day);
            var home=RebirthLife.homeOptions(t,s.day,s.minute);
            if(adult!=null){
                add(result,"rebirth-routine","Resume daily routine / Riprendi routine");
                for(String role:adult.jobs())add(result,"rebirth-job-"+role,"Choose occupation / Professione: "+role);
                for(String id:adult.destinations()){
                    var p=TownLife.Place.valueOf(id);
                    if(p!=c.place&&(!id.startsWith("OUTER_")||map.point(p).distance(map.point(c.place))<100))
                        add(result,"rebirth-travel-"+id,"Travel / Vai → "+p.label);
                }
            }
            var cafe=RebirthLife.cafe(t,s.day,s.minute);
            if(cafe!=null&&cafe.open()){
                for(var order:cafe.orders())if(order.available())add(result,"rebirth-cafe-"+order.id(),"Bar Centrale · "+order.label()+" · €"+order.price());
                if(cafe.canRest())add(result,"rebirth-cafe-rest","Coffee break / Pausa · 20 min");
                for(var guest:cafe.guests())add(result,"rebirth-cafe-chat-"+guest.id(),"Chat at cafe / Conversa: "+guest.name());
            }
            for(var offer:HomeMarketLife.offers(t,s.minute)){
                if(offer.canBuy())add(result,"rebirth-property-buy-"+offer.id(),"Buy / Compra "+offer.name()+" · €"+offer.price());
                if(offer.canSell())add(result,"rebirth-property-sell-"+offer.id(),"Sell / Vendi "+offer.name()+" · €"+(offer.resale()-offer.arrears())+" net");
            }
            if(home!=null){
                for(String action:home.actions())add(result,"rebirth-home-"+action, switch(action){
                    case "tap" -> "Drink tap water / Bevi dal rubinetto";
                    case "drink" -> "Drink stored water / Bevi acqua dalle scorte";
                    case "shower" -> "Take a shower / Fai la doccia";
                    case "toilet" -> "Use toilet / Usa il WC";
                    case "tv" -> "Watch television / Guarda la TV";
                    case "buy-washer" -> "Buy washing machine (€60) / Compra lavatrice (€60)";
                    default -> "Home / Casa: "+action;
                });
                if(home.atHome()){
                    add(result,"rebirth-home-exit","Leave home / Esci");
                    if(FamilyDoorLife.canManage(t,c)){
                        add(result,"rebirth-door-lock","Lock family door (1 hour) / Chiudi porta (1 ora)");
                        add(result,"rebirth-door-unlock","Unlock family door / Apri porta");
                    }
                }
            }
        }
        for(var other:RebirthLife.conversationPartners(t,s.day))add(result,"rebirth-chat-"+other.id,"Talk / Parla: "+other.name);
        return List.copyOf(result);
    }
    static String familyLabel(RebirthLife.Family f){
        return f.firstName()+" ("+f.firstAge()+") + "+f.secondName()+" ("+f.secondAge()+")"
                +" · "+f.firstJob()+" / "+f.secondJob()
                +" · "+(f.ownedHome()==null?f.district():f.ownedHome()+" / "+f.district())
                +" · "+f.children().size()+" children / figli"
                +" · €"+f.walletTotal()+" cash / contanti"
                +" · €"+f.familySavings()+" savings / risparmi"
                +" · €"+f.unpaidBills()+" bills / bollette"
                +" · "+(f.sharedHome()?"Shared home / Casa condivisa":"Separate homes / Case separate");
    }
    private static void add(List<GeoProjection.Choice> choices,String id,String label){choices.add(new GeoProjection.Choice(id,label));}
    static boolean canWalk(TownLife.Town t,WorldState s){
        var c=RebirthLife.child(t);
        return RebirthLife.active(t)&&c!=null&&c.age>=6&&RebirthLife.awakePresent(c)&&!JusticeLife.confined(t)&&!NpcJusticeLife.confined(t,c,s)
                &&!PedestrianEmergencyLife.waiting(t,c)&&!PedestrianImpactLife.fallen(t,s,c)
                // Sick leave prevents work, not ordinary walking.
                &&!"IN_CUSTODY".equals(c.activity)
                &&(RebirthLife.linkedChild(t,c)||RebirthLife.linkedAdult(t,c));
    }
    // Public geographic proximity is validated by GeoProjection, not the old district registry.
    static boolean canGeoStreetTalk(TownLife.Town t,WorldState s,TownLife.Citizen c){
        var self=RebirthLife.child(t);
        return RebirthLife.linkedAdult(t,self)&&canWalk(t,s)&&!atHome(self)&&c!=self
                &&c!=null&&c.alive&&!"SLEEPING".equals(c.activity)&&!NpcJusticeLife.confined(t,c,s)&&GeoProjection.outdoor(c);
    }
    static boolean canTalk(TownLife.Town t,TownLife.Citizen c){
        var self=RebirthLife.child(t);
        return self!=null&&self.age>=3&&RebirthLife.awakePresent(self)&&RebirthLife.awakePresent(c)
                &&RebirthLife.visible(t).contains(c)&&!JusticeLife.confined(t);
    }
    static boolean atHome(TownLife.Citizen c){return c!=null&&c.alive&&c.travelRemaining==0&&c.currentSpace().equals(c.homeUnit);}
    record HouseholdMember(String name,String relationship,String status,boolean sameHome){}
    static List<HouseholdMember> householdStatus(TownLife.Town t){
        var self=RebirthLife.child(t);
        if(self==null||!self.alive)return List.of();
        int a=DemographyLife.get(t,self,"parent-a"),b=DemographyLife.get(t,self,"parent-b");
        return t.people.values().stream().filter(c->c!=self&&
            (RebirthLife.together(self,c)&&c.alive||(c.generationIndex>0&&(c.generationIndex==a||c.generationIndex==b))))
            .sorted(Comparator.comparingInt((TownLife.Citizen c)->c.generationIndex>0&&(c.generationIndex==a||c.generationIndex==b)?0:1).thenComparing(c->c.name))
            .map(c->new HouseholdMember(c.name,c.generationIndex>0&&(c.generationIndex==a||c.generationIndex==b)?"PARENT":ChildProtectionLife.isCarer(t,self,c)?"CAREGIVER":"HOUSEMATE",
                !c.alive?"DECEASED":c.travelRemaining>0?"TRAVELING":HomeRoutineLife.atHome(c)?("SLEEPING".equals(c.activity)?"SLEEPING":"AT_HOME"):c.activity,
                RebirthLife.together(self,c))).limit(24).toList();
    }
    static List<TownLife.Citizen> householdMembers(TownLife.Town t,TownLife.Citizen self){
        if(!atHome(self))return List.of();
        return t.people.values().stream().filter(c->c!=self&&HomeRoutineLife.atHome(c)&&RebirthLife.together(self,c))
            .sorted(Comparator.comparingInt((TownLife.Citizen c)->c.generationIndex>0&&(c.generationIndex==DemographyLife.get(t,self,"parent-a")||c.generationIndex==DemographyLife.get(t,self,"parent-b"))?0:1).thenComparing(c->c.id)).limit(8).toList();
    }
    static List<GeoProjection.Actor> household(TownLife.Town t,WorldState s,GeoProjection map){
        var self=RebirthLife.child(t);if(!atHome(self))return List.of();
        var people=new ArrayList<>(householdMembers(t,self));
        for(var guest:YouthClubLife.guests(t,s,self))if(!people.contains(guest)&&people.size()<8)people.add(guest);
        return GeoHome.actors(t,s,map.point(self.place),people,c->canTalk(t,c));
    }
}
