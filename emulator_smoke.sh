#!/usr/bin/env bash
# اختبار نسخة موقعة على محاكي أندرويد مؤقت يدعم الصوت، في بيئة أوبونتو.
set -euo pipefail
apk=${1:?}
pkg=com.disha.audioplayer
mkdir -p evidence
python3 -m venv .venv && source .venv/bin/activate
if [[ ${USE_EMULATOR_AUDIO:-0} == 1 ]]; then python3 -m pip install -q grpcio-tools==1.71.0; fi
echo "::notice::Starting emulator test on $(adb shell getprop ro.build.version.release)"
stage=boot
diagnose() {
    echo "::notice::Files $(ls -l evidence/ | awk '{print $5,$9}'|tr "\n" ",")"
    echo "::notice::Surface $(adb shell dumpsys SurfaceFlinger --list |grep -i disha|head -c 200|tr "\n" " ") audio $(pactl list short sinks|head -c 170)"
    adb logcat -d -t 2000 >evidence/log.txt || true
    adb shell dumpsys media_session >evidence/session.txt || true
    adb shell dumpsys audio >evidence/audio.txt || true
    adb exec-out screencap -p >evidence/final.png || true
    echo "::notice::Stage=$stage $(pactl list short sink-inputs | head -c 160) $(grep -E 'Playback error|FATAL EXCEPTION|AndroidRuntime.*Exception|state=PlaybackState' evidence/{log,session}.txt | tail -4 |cut -c1-180|tr '\n' ' ')"
}
trap diagnose EXIT
adb shell input keyevent 82
adb shell settings put system screen_off_timeout 600000
adb shell cmd media_session volume --stream 3 --set 12 || true
stage=install
if [[ -n "${PREVIOUS_APK:-}" ]]; then
    adb install -g "$PREVIOUS_APK"
    adb shell am start -W -n "$pkg/.MainActivity"
    sleep 4
fi
adb install -r -g "$apk"
adb shell pm grant "$pkg" android.permission.READ_MEDIA_VIDEO
adb shell pm grant "$pkg" android.permission.READ_MEDIA_AUDIO
stage=fixtures
ffmpeg -loglevel error -y -f lavfi -i "color=c=red:s=640x360:r=24:d=60" -f lavfi -i "sine=frequency=440:sample_rate=48000:duration=60" -vf "drawbox=color=blue:t=fill:enable='lt(mod(t,2),1)'" -c:v libx264 -pix_fmt yuv420p -preset ultrafast -c:a aac -movflags +faststart fixture.mp4
ffmpeg -loglevel error -y -f lavfi -i "sine=frequency=880:sample_rate=48000:duration=60" -c:a libmp3lame music.mp3
ffprobe -v error -show_entries stream=codec_name fixture.mp4 | tee evidence/streams.txt
grep -q h264 evidence/streams.txt
grep -q aac evidence/streams.txt
play_fixture() {
    local file=$1 path=$2 media=$3 type=$4 id=""
    adb push "$file" "/sdcard/$path/$file"
    adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d "file:///sdcard/$path/$file"
    for i in {1..25}; do
        id=$(adb shell content query --uri "content://media/external/$media/media" --projection _id:_display_name | sed -n "/$file/s/.*_id=\([0-9]*\).*/\1/p" | head -1)
        if [[ -n "$id" ]]; then break; fi
        sleep 1
    done
    test -n "$id"
    adb shell am start -W -a android.intent.action.VIEW -d "content://media/external/$media/media/$id" -t "$type" -n "$pkg/.MainActivity"
    sleep 5
}
record_sound() {
    if [[ ${USE_EMULATOR_AUDIO:-0} == 1 ]]; then
        python3 "$(dirname "$0")/emulator_audio.py" "evidence/$1.pcm"
        return $?
    fi
    timeout 16 ffmpeg -y -loglevel error -f pulse -i disha.monitor -t 5 -ac 1 -ar 16000 -f s16le "evidence/$1.pcm"
}
stage=video
play_fixture fixture.mp4 Movies video video/mp4
record_sound video &
pid=$!
for i in {1..10}; do
    adb exec-out screencap -p >"evidence/frame$i.png"
    sleep 0.31
done
wait "$pid" || echo "لم يتم التسجيل"
stage=audio
play_fixture music.mp3 Music audio audio/mpeg
record_sound audio || echo "لم يتم التسجيل"
adb shell input keyevent KEYCODE_HOME
sleep 2
record_sound background || echo "لم يتم التسجيل"
stage=verify
python3 - <<'PY'
import array, pathlib, subprocess, math
root=pathlib.Path('evidence')
def tone(name,hz):
    data=array.array('h')
    path=root/(name+'.pcm')
    if not path.exists(): return 0
    data.frombytes(path.read_bytes())
    matched=0
    for i in range(0,len(data)-1599,1600):
        block=data[i:i+1600]
        rms=math.sqrt(sum(v*v for v in block)/len(block))
        if rms<10: continue
        crossings=sum(a<=0<b for a,b in zip(block,block[1:]))
        if abs(crossings*10-hz)<=25: matched+=1
    return matched
def frame(path):
    rgb=subprocess.check_output(['ffmpeg','-loglevel','error','-i',str(path),'-vf','scale=64:100','-pix_fmt','rgb24','-f','rawvideo','-'])
    pixels=list(zip(rgb[::3],rgb[1::3],rgb[2::3]))
    if sum(r>160 and b<85 and g<85 for r,g,b in pixels)>250: return 'R'
    if sum(b>160 and r<85 and g<85 for r,g,b in pixels)>250: return 'B'
    return '-'
frames=''.join(frame(root/f'frame{i}.png') for i in range(1,11))
counts=[tone('video',440),tone('audio',880),tone('background',880)]
result=f'frames={frames} matched_100ms_windows_AAC_MP3_Home={counts}'
print('::notice::'+result,flush=True)
(root/'result.txt').write_text(result)
assert frames.count('R')>=2 and frames.count('B')>=2
assert min(counts)>=10
PY
stage=passed
