extends Node3D
## Jointed rigid-body proxy for the procedural resident mesh.
var torso: RigidBody3D
var source: Node3D
var hidden: Array[Node3D]=[]

func _part(at: Transform3D,size: Vector3,mass_kg: float) -> RigidBody3D:
    var body:=RigidBody3D.new()
    body.mass=mass_kg
    body.collision_layer=0
    body.collision_mask=1
    body.linear_damp=1.2
    body.angular_damp=1.6
    var collision:=CollisionShape3D.new()
    var box:=BoxShape3D.new()
    box.size=size
    collision.shape=box
    body.add_child(collision)
    add_child(body)
    body.global_transform=at
    return body

func configure(person: Node3D) -> void:
    source=person
    top_level=true
    global_transform=Transform3D.IDENTITY
    var basis_at:=person.global_transform.basis.orthonormalized()
    var origin:=person.global_position
    torso=_part(Transform3D(basis_at,origin+basis_at*Vector3(0,1.14,0)),Vector3(.42,.82,.27),18.0)
    for child in person.get_children():
        if child==self or not child is Node3D or not child.visible:continue
        var visual: Node3D=child
        if visual.name in ["ArmL","ArmR","LegL","LegR"]:
            var arm: bool=str(visual.name).begins_with("Arm")
            var center:=Vector3(0,-.24 if arm else -.35,0)
            var part:=_part(Transform3D(basis_at,visual.global_position+basis_at*center),Vector3(.16,.46,.17) if arm else Vector3(.19,.72,.20),3.0 if arm else 7.0)
            for mesh in visual.get_children():
                if not mesh is Node3D:continue
                var duplicate: Node3D=mesh.duplicate()
                part.add_child(duplicate)
                duplicate.position-=center
            var joint:=PinJoint3D.new()
            add_child(joint)
            joint.global_position=visual.global_position
            joint.node_a=torso.get_path()
            joint.node_b=part.get_path()
        elif visual is MeshInstance3D:
            var duplicate: Node3D=visual.duplicate()
            torso.add_child(duplicate)
            duplicate.position-=Vector3(0,1.14,0)
        else:
            continue
        hidden.append(visual)
        visual.hide()
    torso.apply_central_impulse(basis_at*Vector3(0,0,5))
    torso.apply_torque_impulse(basis_at*Vector3(2.5,0,0))

func restore() -> void:
    for visual in hidden:
        if is_instance_valid(visual):visual.show()
    queue_free()
