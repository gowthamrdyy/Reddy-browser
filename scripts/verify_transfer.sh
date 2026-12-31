#!/usr/bin/env bash
set -euo pipefail
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
export RD_TMP="$tmp"
cat > "$tmp/Bridge.java" <<'JAVA'
import java.nio.file.*;
import org.reddybrowser.mobile.ProfileArchive;
public class Bridge {
  public static void main(String[] args)throws Exception {
    char[] pass="demo only 12345".toCharArray();
    ProfileArchive a;
    try(var in=Files.newInputStream(Path.of(args[0]))){a=ProfileArchive.open(in,pass);}
    if(!a.linksOnly || !a.links.contains("https://example.org/first"))throw new AssertionError();
    a.links.add("https://example.org/second");
    Files.write(Path.of(args[1]),a.seal(pass));
  }
}
JAVA
javac -d "$tmp" android/src/org/reddybrowser/mobile/{Navigation,Session,LibraryData,StudyData,ProfileArchive}.java "$tmp/Bridge.java"
node --input-type=module <<'JS'
import fs from 'node:fs';
import {execFileSync} from 'node:child_process';
import assert from 'node:assert/strict';
const pack=Function(fs.readFileSync('browser/desktop/transfer.js','utf8')+';return portableLinks')();
const dir=process.env.RD_TMP,a=dir+'/a',b=dir+'/b', pass='demo only 12345';
fs.writeFileSync(a,await pack(pass,['https://example.org/first']));
execFileSync('java',['-cp',dir,'Bridge',a,b]);
const data=new Uint8Array(fs.readFileSync(b));
assert.deepEqual((await pack(pass,data)).sort(),['https://example.org/first','https://example.org/second']);
await assert.rejects(pack('wrong password',data));
await assert.rejects(pack(pass,['javascript:alert(0)']));
data[55]^=1;
await assert.rejects(pack(pass,data));
console.log('Desktop → Java → desktop transfer, bad password, URL and tamper checks passed');
JS
