extends AudioStreamPlayer
## Original synthesized ambient loop. No external recordings or dependencies.
func _ready() -> void:
    var rate: int=16000
    var beat: float=0.75
    var duration: float=beat*32.0
    var frames: int=int(duration*rate)
    var pcm:=PackedByteArray()
    pcm.resize(frames*2)
    var chords: Array=[[48,55,60,64],[45,52,57,60],[50,57,62,65],[43,50,55,62]]
    var melody: Array=[72,76,79,76,71,74,76,74,69,72,76,72,67,71,74,71,74,77,81,77,72,74,77,74,71,74,79,74,67,71,74,71]
    var frequencies: Dictionary={}
    for note in range(40,90):frequencies[note]=440.0*pow(2.0,(float(note)-69.0)/12.0)
    for i in range(frames):
        var t: float=float(i)/rate
        var b: int=int(t/beat)
        var f: float=fmod(t,beat)/beat
        var chord: Array=chords[mini(3,int(b/8.0))]
        var env: float=sin(PI*f)*exp(-f*1.8)
        var tone: float=sin(TAU*float(frequencies[int(melody[b])])*t)*env*0.10
        var chord_env: float=sin(PI*fmod(t,beat*8.0)/(beat*8.0))
        for note in chord:
            tone+=sin(TAU*float(frequencies[int(note)])*t)*chord_env*0.032
        tone+=sin(TAU*float(frequencies[int(chord[0])])*t)*env*0.045
        var fade: float=minf(1.0,minf(t,duration-t)/0.15)
        pcm.encode_s16(i*2,int(clampf(tone*fade,-1.0,1.0)*32767.0))
    var audio:=AudioStreamWAV.new()
    audio.format=AudioStreamWAV.FORMAT_16_BITS
    audio.mix_rate=rate
    audio.stereo=false
    audio.loop_mode=AudioStreamWAV.LOOP_FORWARD
    audio.loop_begin=0
    audio.loop_end=frames
    audio.data=pcm
    stream=audio
    volume_db=-17.0
    play()

func toggle() -> void:
    stream_paused=not stream_paused
