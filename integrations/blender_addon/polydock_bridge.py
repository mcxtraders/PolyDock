bl_info = {
    "name": "PolyDock Bridge",
    "author": "PolyDock contributors",
    "version": (0, 1, 0),
    "blender": (3, 6, 0),
    "location": "Edit > Preferences > Add-ons",
    "description": "Loopback-only, allowlisted scene tools for PolyDock",
    "category": "3D View",
}

import bpy
import json
import math
import queue
import socketserver
import threading
from mathutils import Euler, Vector

HOST = "127.0.0.1"
PORT = 8765
_REQUESTS = queue.Queue()
_SERVER = None
_SERVER_THREAD = None
_TIMER_REGISTERED = False


def _safe_name(value, field):
    if not isinstance(value, str) or not value.strip() or len(value) > 128:
        raise ValueError("Invalid " + field)
    return value


def _vector(value, field, low, high):
    if value is None:
        return None
    if not isinstance(value, list) or len(value) != 3:
        raise ValueError(field + " must be a three-number array")
    result = []
    for item in value:
        if isinstance(item, bool) or not isinstance(item, (int, float)):
            raise ValueError(field + " must contain numbers")
        number = float(item)
        if not math.isfinite(number) or number < low or number > high:
            raise ValueError(field + " is out of range")
        result.append(number)
    return result


def _execute(tool, args):
    if not isinstance(args, dict):
        raise ValueError("arguments must be an object")

    if tool == "scene.inspect":
        if args:
            raise ValueError("scene.inspect accepts no arguments")
        return {
            "scene": bpy.context.scene.name,
            "objects": [
                {"name": obj.name, "type": obj.type}
                for obj in bpy.context.scene.objects
            ],
            "object_count": len(bpy.context.scene.objects),
        }

    if tool == "object.create_primitive":
        if set(args) - {"primitive", "name", "location"}:
            raise ValueError("Unsupported argument")
        primitive = args.get("primitive")
        operators = {
            "CUBE": bpy.ops.mesh.primitive_cube_add,
            "UV_SPHERE": bpy.ops.mesh.primitive_uv_sphere_add,
            "CYLINDER": bpy.ops.mesh.primitive_cylinder_add,
            "PLANE": bpy.ops.mesh.primitive_plane_add,
        }
        if primitive not in operators:
            raise ValueError("Unsupported primitive")
        location = _vector(args.get("location"), "location", -10000, 10000)
        requested_name = args.get("name")
        if requested_name is not None:
            requested_name = _safe_name(requested_name, "name")
        operators[primitive](location=location or (0, 0, 0))
        obj = bpy.context.object
        if requested_name is not None:
            obj.name = requested_name
        return {"name": obj.name, "type": obj.type}

    if tool == "object.set_transform":
        if set(args) - {"object_name", "location", "rotation", "scale"}:
            raise ValueError("Unsupported argument")
        name = _safe_name(args.get("object_name"), "object_name")
        if not any(key in args for key in ("location", "rotation", "scale")):
            raise ValueError("At least one transform field is required")
        obj = bpy.data.objects.get(name)
        if obj is None:
            raise ValueError("Object not found")
        location = _vector(args.get("location"), "location", -10000, 10000)
        rotation = _vector(args.get("rotation"), "rotation", -6283.2, 6283.2)
        scale = _vector(args.get("scale"), "scale", 0.000001, 1000)
        if location is not None:
            obj.location = Vector(location)
        if rotation is not None:
            obj.rotation_euler = Euler(rotation, obj.rotation_mode)
        if scale is not None:
            obj.scale = Vector(scale)
        return {"name": obj.name, "location": list(obj.location), "scale": list(obj.scale)}

    if tool == "object.duplicate":
        if set(args) != {"object_name"}:
            raise ValueError("object.duplicate requires object_name only")
        name = _safe_name(args.get("object_name"), "object_name")
        source = bpy.data.objects.get(name)
        if source is None:
            raise ValueError("Object not found")
        duplicate = source.copy()
        if source.data is not None:
            duplicate.data = source.data.copy()
        bpy.context.collection.objects.link(duplicate)
        duplicate.location.x += 1.0
        return {"name": duplicate.name, "source": source.name}

    if tool == "object.delete":
        if set(args) != {"object_name", "confirm"} or args.get("confirm") is not True:
            raise ValueError("Deletion requires explicit confirmation")
        name = _safe_name(args.get("object_name"), "object_name")
        obj = bpy.data.objects.get(name)
        if obj is None:
            raise ValueError("Object not found")
        bpy.data.objects.remove(obj, do_unlink=True)
        return {"deleted": name}

    raise ValueError("Tool is not allowlisted")


class _Handler(socketserver.StreamRequestHandler):
    def handle(self):
        try:
            raw = self.rfile.readline(65537)
            if not raw or len(raw) > 65536:
                raise ValueError("Request is empty or too large")
            request = json.loads(raw.decode("utf-8"))
            if not isinstance(request, dict) or set(request) - {"tool", "arguments"}:
                raise ValueError("Invalid request envelope")
            tool = request.get("tool")
            if tool not in {
                "scene.inspect",
                "object.create_primitive",
                "object.set_transform",
                "object.duplicate",
                "object.delete",
            }:
                raise ValueError("Tool is not allowlisted")
            job = {"tool": tool, "arguments": request.get("arguments", {}),
                   "event": threading.Event(), "response": None}
            _REQUESTS.put(job)
            if not job["event"].wait(timeout=8):
                raise TimeoutError("Blender did not process the request in time")
            response = job["response"]
        except Exception as exc:
            response = {"ok": False, "error": str(exc)}
        self.wfile.write((json.dumps(response) + "\n").encode("utf-8"))


class _LoopbackServer(socketserver.ThreadingTCPServer):
    allow_reuse_address = True
    daemon_threads = True


def _process_requests():
    while True:
        try:
            job = _REQUESTS.get_nowait()
        except queue.Empty:
            break
        try:
            result = _execute(job["tool"], job["arguments"])
            job["response"] = {"ok": True, "result": result}
        except Exception as exc:
            job["response"] = {"ok": False, "error": str(exc)}
        finally:
            job["event"].set()
    return 0.05


def _start_server():
    global _SERVER, _SERVER_THREAD, _TIMER_REGISTERED
    if _SERVER is not None:
        return
    _SERVER = _LoopbackServer((HOST, PORT), _Handler)
    _SERVER_THREAD = threading.Thread(target=_SERVER.serve_forever, daemon=True)
    _SERVER_THREAD.start()
    if not _TIMER_REGISTERED:
        bpy.app.timers.register(_process_requests, first_interval=0.05, persistent=True)
        _TIMER_REGISTERED = True


def _stop_server():
    global _SERVER, _SERVER_THREAD, _TIMER_REGISTERED
    if _SERVER is not None:
        _SERVER.shutdown()
        _SERVER.server_close()
        _SERVER = None
    _SERVER_THREAD = None
    if _TIMER_REGISTERED and bpy.app.timers.is_registered(_process_requests):
        bpy.app.timers.unregister(_process_requests)
    _TIMER_REGISTERED = False


class POLYDOCK_OT_start_bridge(bpy.types.Operator):
    bl_idname = "polydock.start_bridge"
    bl_label = "Start PolyDock Bridge"

    def execute(self, context):
        try:
            _start_server()
            self.report({"INFO"}, "PolyDock bridge listening on 127.0.0.1:8765")
            return {"FINISHED"}
        except OSError as exc:
            self.report({"ERROR"}, str(exc))
            return {"CANCELLED"}


class POLYDOCK_OT_stop_bridge(bpy.types.Operator):
    bl_idname = "polydock.stop_bridge"
    bl_label = "Stop PolyDock Bridge"

    def execute(self, context):
        _stop_server()
        self.report({"INFO"}, "PolyDock bridge stopped")
        return {"FINISHED"}


class POLYDOCK_PT_bridge(bpy.types.Panel):
    bl_label = "PolyDock Bridge"
    bl_idname = "POLYDOCK_PT_bridge"
    bl_space_type = "VIEW_3D"
    bl_region_type = "UI"
    bl_category = "PolyDock"

    def draw(self, context):
        layout = self.layout
        layout.label(text="Loopback-only scene tools")
        layout.operator("polydock.start_bridge")
        layout.operator("polydock.stop_bridge")


_CLASSES = (
    POLYDOCK_OT_start_bridge,
    POLYDOCK_OT_stop_bridge,
    POLYDOCK_PT_bridge,
)


def register():
    for cls in _CLASSES:
        bpy.utils.register_class(cls)


def unregister():
    _stop_server()
    for cls in reversed(_CLASSES):
        bpy.utils.unregister_class(cls)


if __name__ == "__main__":
    register()
