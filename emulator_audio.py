"""التقاط خرج صوت المحاكي المحلي عبر واجهة Android Emulator الرسمية للاختبار فقط."""
import sys
from pathlib import Path
from tempfile import TemporaryDirectory
import grpc
from grpc_tools import protoc

# الحقول المستخدمة من ملف emulator_controller.proto الرسمي.
schema = """
syntax = "proto3";
package android.emulation.control;
message AudioFormat {
  uint64 samplingRate = 1;
  int32 channels = 2;
  int32 format = 3;
}
message AudioPacket {
  AudioFormat format = 1;
  uint64 timestamp = 2;
  bytes audio = 3;
}
"""
with TemporaryDirectory() as folder:
    source = Path(folder, 'sound.proto')
    source.write_text(schema)
    if protoc.main(['protoc', '-I'+folder, '--python_out='+folder, str(source)]):
        raise RuntimeError("لم يتم تجهيز تنسيق الصوت")
    sys.path.insert(0, folder)
    from sound_pb2 import AudioFormat, AudioPacket

with grpc.insecure_channel('127.0.0.1:8554') as channel, open(sys.argv[1], 'wb') as output:
    stream = channel.unary_stream('/android.emulation.control.EmulatorController/streamAudio',
                                  request_serializer=AudioFormat.SerializeToString,
                                  response_deserializer=AudioPacket.FromString)
    try:
        for packet in stream(AudioFormat(samplingRate=16000, channels=0, format=1), timeout=9):
            output.write(packet.audio)
            if output.tell() >= 160000:
                break
    except grpc.RpcError as error:
        print('::notice::Audio RPC',error.code(),error.details()[:150])
        raise
