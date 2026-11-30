package com.holovin.npclife;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/geo")
@ConditionalOnProperty(name="living-alibi.geo-graph")
public final class GeoController {
    private final GameSession session;
    private final GeoProjection map;
    private long lastTick=System.nanoTime();
    GeoController(GameSession session,@Value("${living-alibi.geo-graph}") String graph)throws Exception{
        this.session=session;this.map=new GeoProjection(Path.of(graph));
    }
    static void validate(double x,double z){
        if(!Double.isFinite(x)||!Double.isFinite(z)||Math.abs(x)>100000||Math.abs(z)>100000)
            throw new IllegalArgumentException("Invalid map coordinates");
    }
    @GetMapping("/nearby")
    public synchronized GeoProjection.View nearby(@RequestParam(name="x",defaultValue="0") double x,@RequestParam(name="z",defaultValue="0") double z,
            @RequestParam(name="conversation",defaultValue="") String conversation)throws SQLException{
        validate(x,z);
        long started=System.nanoTime();
        session.geoConversation(conversation,x,z);
        long now=System.nanoTime();int minutes=(int)Math.min(3,(now-lastTick)/5_000_000_000L);
        if(minutes>0){lastTick=now;session.geoTick(minutes);}
        long afterTick=System.nanoTime();
        var view=session.geoNearby(map,x,z);
        long duration=(System.nanoTime()-started)/1_000_000L;
        if(duration>1500)System.getLogger(GeoController.class.getName()).log(System.Logger.Level.WARNING,"Slow nearby update: "+duration+" ms, tick="+(afterTick-started)/1_000_000L+" ms, projection="+(System.nanoTime()-afterTick)/1_000_000L+" ms, population="+view.population());
        return view;
    }
    // Preserve the direct Java entry point used by older fixtures.
    public GeoProjection.View nearby(double x,double z)throws SQLException{return nearby(x,z,"");}
    public record Enter(String destination,double x,double z){}
    public record Speak(String id,String message,String language,double x,double z){}
    @PostMapping("/enter")
    public Map<String,String> enter(@RequestBody Enter r)throws SQLException{
        validate(r.x,r.z);session.geoEnter(map,r.destination,r.x,r.z);
        return Map.of("message","District synchronized.");
    }
    @PostMapping("/speak")
    public GameSession.GeoSpeech speak(@RequestBody Speak r)throws SQLException{
        validate(r.x,r.z);
        if(r.message==null||r.message.isBlank()||r.message.length()>400)throw new IllegalArgumentException("Enter a message up to 400 characters.");
        long start=System.nanoTime();
        try{return session.geoSpeakReply(map,r.id,r.message,r.language,r.x,r.z);}
        finally{System.getLogger(GeoController.class.getName()).log(System.Logger.Level.INFO,"NPC dialogue completed in "+(System.nanoTime()-start)/1_000_000+" ms");}
    }
    public record Driving(String command,double x,double z,int turn){}
    @PostMapping("/drive")
    public GeoDrive.Pose drive(@RequestBody Driving r)throws SQLException{
        validate(r.x,r.z);
        if(r.command==null)throw new IllegalArgumentException("Choose driving command.");
        return session.geoDriveControl(map,r.command,r.x,r.z,r.turn,System.nanoTime());
    }
    public record Action(String id,double x,double z){}
    @PostMapping("/action")
    public GeoProjection.ActionResult action(@RequestBody Action r)throws SQLException{
        validate(r.x,r.z);
        boolean custody=r.id!=null&&r.id.startsWith("custody-");
        long start=System.nanoTime();
        if(custody)System.getLogger(GeoController.class.getName()).log(System.Logger.Level.INFO,"Custody request: "+r.id);
        try{return session.geoAction(map,r.id,r.x,r.z);}
        finally{if(custody)System.getLogger(GeoController.class.getName()).log(System.Logger.Level.INFO,"Custody request finished: "+r.id+" elapsed_ms="+(System.nanoTime()-start)/1_000_000L);}
    }
    @ExceptionHandler(GeoCustodyDialogue.ModelUnavailable.class)
    @ResponseStatus(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE)
    public Map<String,String> dialogueUnavailable(GeoCustodyDialogue.ModelUnavailable e){return Map.of("message",e.getMessage());}
    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(org.springframework.http.HttpStatus.BAD_REQUEST)
    public Map<String,String> error(IllegalArgumentException e){return Map.of("message",e.getMessage());}
}
