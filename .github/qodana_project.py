from pathlib import Path
from xml.etree import ElementTree as ET


namespace = "http://maven.apache.org/POM/4.0.0"
ET.register_namespace("", namespace)
project = ET.parse("SteorraBE/steorra/pom.xml")
root = project.getroot()
root.find("{*}artifactId").text = "network-analysis"
build = root.find("{*}build")
plugins = build.find("{*}plugins")
for plugin in list(plugins):
    if plugin.findtext("{*}artifactId") not in {"build-helper-maven-plugin", "maven-compiler-plugin"}:
        plugins.remove(plugin)

sources = build.findall(".//{*}sources/{*}source")
if {source.text for source in sources} != {"${project.basedir}/../../Network", "${project.basedir}/../../Network/tests"}:
    raise SystemExit("Select a SteorraBE revision with standalone Network support.")
for source in sources:
    source.text = source.text.replace("/../../Network", "")
ET.SubElement(build, "sourceDirectory").text = "SteorraBE/steorra/src/main/java"
ET.SubElement(build.find(".//{*}excludes"), "exclude").text = "SteorraBE/**"
with Path("pom.xml").open("xb") as output:
    project.write(output, encoding="utf-8", xml_declaration=True)
