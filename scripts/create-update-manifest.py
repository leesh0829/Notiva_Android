"""Build update metadata from the signed APK, never from duplicated version constants."""
import hashlib,json,os,pathlib,re,subprocess,sys
apk=pathlib.Path(sys.argv[1]);repo=sys.argv[2];expected_package=sys.argv[3];tag=sys.argv[4] if len(sys.argv)>4 else 'auto'
sdk=pathlib.Path(os.environ.get('ANDROID_HOME') or os.environ['ANDROID_SDK_ROOT'])
tools=list((sdk/'build-tools').glob('*/aapt'))
if not tools:raise SystemExit('Linux Android SDK aapt is required')
aapt=max(tools,key=lambda p:tuple(int(x) for x in p.parent.name.split('.') if x.isdigit()))
badging=subprocess.check_output([str(aapt),'dump','badging',str(apk)],text=True)
match=re.search(r"^package: name='([^']+)' versionCode='([0-9]+)' versionName='([^']+)'",badging,re.M)
if not match:raise SystemExit('Cannot read APK identity')
package,code,version=match.groups();code=int(code)
if package!=expected_package or code<=0 or not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+",version):raise SystemExit('Invalid APK identity/version')
if tag=='auto':tag='android-v'+version
if tag!='android-v'+version:raise SystemExit('Tag must match the actual APK version')
if not re.fullmatch(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+",repo):raise SystemExit('Invalid release repository')
size=apk.stat().st_size
if not 0<size<=512*1024*1024:raise SystemExit('APK size exceeds update limit')
print(json.dumps({'versionCode':code,'versionName':version,'packageName':package,'apkUrl':f'https://github.com/{repo}/releases/download/{tag}/{apk.name}','sha256':hashlib.sha256(apk.read_bytes()).hexdigest(),'size':size,'releaseUrl':f'https://github.com/{repo}/releases/tag/{tag}'},indent=2))
