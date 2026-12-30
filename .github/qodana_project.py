from pathlib import Path
from xml.etree import ElementTree as ET


def write(path, root):
    ET.indent(root)
    with Path(path).open("xb") as output:
        ET.ElementTree(root).write(output, encoding="utf-8", xml_declaration=True)


prefix = "com.jaiden.steorra.core.network"
server = Path("SteorraBE/steorra/src/main/java")
jars = sorted(Path(".idea/lib").glob("*.jar"))
if not jars or not (server / "com/jaiden/steorra/core/Server.java").is_file():
    raise SystemExit("Resolve SteorraBE dependencies and check out its Java sources before analysis.")

project = ET.Element("project", version="4")
modules = ET.SubElement(ET.SubElement(project, "component", name="ProjectModuleManager"), "modules")
ET.SubElement(modules, "module", fileurl="file://$PROJECT_DIR$/Network.iml", filepath="$PROJECT_DIR$/Network.iml")
write(".idea/modules.xml", project)

module = ET.Element("module", type="JAVA_MODULE", version="4")
manager = ET.SubElement(module, "component", name="NewModuleRootManager", LANGUAGE_LEVEL="JDK_21",
                        **{"inherit-compiler-output": "true"})
base = "file://$MODULE_DIR$"
content = ET.SubElement(manager, "content", url=base)
ET.SubElement(content, "sourceFolder", url=base, isTestSource="false", packagePrefix=prefix)
ET.SubElement(content, "sourceFolder", url=base + "/tests", isTestSource="true", packagePrefix=prefix)
ET.SubElement(content, "sourceFolder", url=base + "/" + server.as_posix(), isTestSource="false")
for folder in ("target", "SteorraBE/steorra/src/test", "SteorraBE/plugin-starter", "SteorraBE/steorra/tools"):
    ET.SubElement(content, "excludeFolder", url=base + "/" + folder)

ET.SubElement(manager, "orderEntry", type="inheritedJdk")
ET.SubElement(manager, "orderEntry", type="sourceFolder", forTests="false")
library = ET.SubElement(ET.SubElement(manager, "orderEntry", type="module-library"), "library")
classes = ET.SubElement(library, "CLASSES")
for jar in jars:
    ET.SubElement(classes, "root", url="jar://$MODULE_DIR$/" + jar.as_posix() + "!/")
write("Network.iml", module)
