import os,sys,struct,subprocess,base64,yaml
from pathlib import Path
d=Path(sys.argv[1])
for name in ['seed.img','fresh.img']:
    data=(d/name).read_bytes()
    assert len(data)==1474560
    start,size=struct.unpack_from('<HI',data,19*512+32*4+26)
    pos=(31+start)*512
    config=yaml.safe_load(data[pos:pos+size])
    if name=='seed.img':
        assert not config['users'] and 'chpasswd' not in config and not config['ssh_deletekeys']
    else: assert config['users'][0]['name']=='pocket'
    assert len(config['write_files'])==4
    for f in config['write_files']:
        p=d/Path(f['path']).name
        p.write_bytes(base64.b64decode(f['content']))
        if p.suffix=='.service':
            assert 'WantedBy=multi-user.target' in p.read_text()
        else:subprocess.run(['bash','-n',p],check=True)
net=(d/'winpocket-network').read_text()
setup=(d/'winpocket-setup').read_text()
for old in ['/usr/','/etc/','/var/','/dev/']:
    setup=setup.replace(old,str(d)+old)
setup=setup.replace(str(d)+'/usr/local/sbin/winpocket-network','checknetwork')
for path in ['etc/X11','var/lib','var/log','dev']:(d/path).mkdir(parents=True,exist_ok=True)
mock="""
ip(){ echo default via 10.0.2.2 dev enp0s3; }
timeout(){ [[ "$dns" == "$works" ]]; }
resolvectl(){ echo "$*" >>events; }
systemctl(){ echo "$*" >>events; }
checknetwork(){ return 0; }
dpkg(){ return 0; }
sleep(){ return 0; }
apt-get(){ echo "$*" >>events; return "$broken"; }
id(){ return 0; }
"""
for script,works,broken,expected in [(net,'none',0,1),(net,'1.1.1.1',0,0),(net,'10.0.2.3',0,0),(setup,'',1,1),(setup,'',0,0)]:
    (d/'events').write_text('')
    r=subprocess.run(['bash','-c',mock+script],cwd=d,env=dict(os.environ,works=works,broken=str(broken),dns='initial'))
    assert r.returncode==expected
    events=(d/'events').read_text()
    if script==net:
        assert ('1.1.1.1' in events)==(works!='10.0.2.3')
        assert ('revert' in events)==(works=='none')
    else:
        assert (d/'var/lib/winpocket-desktop-v2').exists()==(not broken)
        if not broken:
            assert 'autologin-user=pocket' in (d/'etc/lightdm/lightdm.conf.d/90-winpocket.conf').read_text()
            assert 'restart lightdm.service' in events
print('Ubuntu seed, script syntax, simulated DNS, package failures and auto-login tests passed.')
