extends Node3D
## First-person inspection view: raised forearms with persistent tattoo decals.
const Preview=preload("res://scripts/GeoTattooPreview.gd")
var last_key:=""
const ART={
    "BROKEN_CHAIN":'<rect x="11" y="21" width="23" height="29" rx="10" transform="rotate(-35 22 35)"/><rect x="45" y="15" width="23" height="29" rx="10" transform="rotate(-35 56 29)"/><path d="M34 16l4 -9M43 49l-4 9"/>',
    "TALLY":'<path d="M22 15v42M33 15v42M44 15v42M55 15v42M13 48l50 -24"/>',
    "CLOSED_GATE":'<rect x="17" y="13" width="46" height="46"/><path d="M28 13v46M40 13v46M52 13v46M17 36h46"/>',
    "LEAF":'<path d="M18 52Q13 15 62 13Q63 57 18 52M18 52L62 13"/>',
    "WAVE":'<path d="M10 37Q25 12 40 37T70 37"/>',
    "STAR":'<path d="M40 9L48 28L69 30L53 44L58 65L40 54L22 65L27 44L11 30L32 28Z"/>'
}

func sync(marks: Array) -> void:
    var ids: Array[String]=[]
    for mark in marks:
        var id:=Preview.design_id(str(mark.get("name","")))
        if ART.has(id):ids.append(id)
    var key:=",".join(ids)
    if key==last_key and get_child_count()>0:return
    last_key=key
    for child in get_children():
        remove_child(child)
        child.queue_free()
    for side in range(2):
        var arm:=MeshInstance3D.new()
        var capsule:=CapsuleMesh.new()
        capsule.radius=0.065
        capsule.height=0.43
        arm.mesh=capsule
        arm.rotation.z=PI/2
        arm.position=Vector3(0,-0.17-side*0.15,-0.64)
        var skin:=StandardMaterial3D.new()
        skin.albedo_color=Color("#c89e7d")
        skin.shading_mode=BaseMaterial3D.SHADING_MODE_UNSHADED
        arm.material_override=skin
        arm.cast_shadow=GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
        add_child(arm)
        for i in range(3):
            var index:=side*3+i
            if index>=ids.size():break
            var image:=Image.new()
            var svg: String='<svg xmlns="http://www.w3.org/2000/svg" width="80" height="72" viewBox="0 0 80 72"><g fill="none" stroke="#30333a" stroke-width="3.2" stroke-linecap="round" stroke-linejoin="round">'+str(ART[ids[index]])+'</g></svg>'
            if image.load_svg_from_string(svg)!=OK:continue
            var decal:=MeshInstance3D.new()
            var quad:=QuadMesh.new()
            quad.size=Vector2(0.095,0.08)
            decal.mesh=quad
            var ink:=StandardMaterial3D.new()
            ink.albedo_texture=ImageTexture.create_from_image(image)
            ink.transparency=BaseMaterial3D.TRANSPARENCY_ALPHA
            ink.shading_mode=BaseMaterial3D.SHADING_MODE_UNSHADED
            decal.material_override=ink
            decal.position=arm.position+Vector3((i-1)*0.105,0,0.067)
            decal.cast_shadow=GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
            add_child(decal)
