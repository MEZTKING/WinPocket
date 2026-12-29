"""Build a read-only FAT12 answer disk with a VFAT long filename."""
import struct
from pathlib import Path
import xml.etree.ElementTree as ET
xml=Path('setup.xml').read_bytes()
root=ET.fromstring(xml)
assert root.find('.//{*}WillWipeDisk').text=='false'
assert root.find('.//{*}AcceptEula') is None
assert 0<len(xml)<32768
b=bytearray(1440*1024)
b[:11]=b'\xeb\x3c\x90MSDOS5.0'
struct.pack_into('<HBHBHHBHHHII',b,11,512,1,1,2,224,2880,240,9,18,2,0,0)
struct.pack_into('<BI11s8s',b,38,41,0x53565750,b'WINPOCKET  ',b'FAT12   ')
b[510:512]=b'\x55\xaa'
n=(len(xml)+511)//512
fat=[4080,4095]+list(range(3,n+2))+[4095,0]
for i in range(0,len(fat)-1,2):
    for base in (512,5120):
        off=base+i*3//2
        b[off:off+3]=(fat[i]+4096*fat[i+1]).to_bytes(3,'little')
name=b'AUTOUN~1XML'
c=0
for v in name:c=(((c&1)<<7)+(c>>1)+v)&255
longname=('Autounattend.xml'+'\0').encode('utf-16le').ljust(52,b'\xff')
off=19*512
for i in (1,0):
    part=longname[i*26:(i+1)*26]
    struct.pack_into('<B10sBBB12sH4s',b,off,66 if i else 1,part[:10],15,0,c,part[10:22],0,part[22:])
    off+=32
struct.pack_into('<11sB14xHI',b,off,name,32,2,len(xml))
b[33*512:33*512+len(xml)]=xml
Path('assets/setup.img').write_bytes(b)
