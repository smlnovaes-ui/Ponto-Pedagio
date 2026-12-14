import subprocess, time, xml.etree.ElementTree as ET, re, shlex, pathlib
pkg='br.com.pontopedagio.app'
def adb(*args): return subprocess.check_output(['adb',*args])
def shell(*args): return adb('shell',' '.join(shlex.quote(a) for a in args))
def capture(name):
    time.sleep(2)
    shell('uiautomator','dump','/sdcard/qa.xml')
    xml=adb('exec-out','cat','/sdcard/qa.xml')
    pathlib.Path('qa/'+name+'.xml').write_bytes(xml)
    pathlib.Path('qa/'+name+'.png').write_bytes(adb('exec-out','screencap','-p'))
    nodes=list(ET.fromstring(xml).iter('node'))
    print(name, [n.get('text') for n in nodes if n.get('text')],flush=True)
    return nodes
def tap(nodes,text):
    candidates=[n for n in nodes if n.get('text')==text or n.get('content-desc')==text]
    if not candidates and any(n.get('scrollable')=='true' for n in nodes):
        shell('input','swipe','250','700','250','300','400')
        nodes=capture('scroll_'+str(int(time.time()*1000)))
        candidates=[n for n in nodes if n.get('text')==text or n.get('content-desc')==text]
    assert candidates, 'Botão ausente: '+text
    x,y,X,Y=map(int,re.findall(r'\d+',candidates[0].get('bounds')))
    shell('input','tap',str((x+X)//2),str((y+Y)//2))
try:
    shell('am','start','-n',pkg+'/.MainActivity')
    n=capture('01_initial')
    tap(n,'Menu de atendimentos e configurações')
    n=capture('02_menu')
    assert any(x.get('text')=='Atendimentos salvos' for x in n)
    shell('input','keyevent','4')
    shell('am','force-stop',pkg)
    msg='Empresa: Teste QA\nCIA: 2\nAss: QA-001\nData: 13/12/2026\nAceite: 07:30\nVeículo: Fit\nPlaca: ABC\nOrigem: Lorena SP\nDestino: Belo Horizonte MG'
    shell('am','start','-a','android.intent.action.SEND','-t','text/plain','--es','android.intent.extra.TEXT',msg,'-n',pkg+'/.MainActivity')
    n=capture('03_chamado')
    tap(n,'Continuar')
    n=capture('04_revisao')
    assert any('QA-001' in x.get('text','') for x in n)
    tap(n,'Confirmar dados')
    for step in range(5,18):
        n=capture(f'{step:02d}_fluxo')
        texts={x.get('text','') for x in n}
        if 'Não possuo extrato' in texts: tap(n,'Não possuo extrato')
        elif 'Hoje' in texts: tap(n,'Hoje')
        elif 'Passeio (2 eixos)' in texts: tap(n,'Passeio (2 eixos)')
        elif 'Dirigindo' in texts: tap(n,'Dirigindo')
        elif any('Qual veículo' in t for t in texts):
            field=next(x for x in n if x.get('class')=='android.widget.EditText')
            x,y,X,Y=map(int,re.findall(r'\d+',field.get('bounds')))
            shell('input','tap',str((x+X)//2),str((y+Y)//2));shell('input','text','Dolphin%sABC1D23')
            shell('input','keyevent','4'); tap(capture(f'{step:02d}_veiculo'),'Continuar')
        elif 'Não lembro / pesquisar alternativas' in texts: tap(n,'Não lembro / pesquisar alternativas')
        elif any('Quando saiu' in t for t in texts):
            field=next(x for x in n if x.get('class')=='android.widget.EditText')
            x,y,X,Y=map(int,re.findall(r'\d+',field.get('bounds')))
            shell('input','tap',str((x+X)//2),str((y+Y)//2));shell('input','text','08:00')
            shell('input','keyevent','4');tap(capture(f'{step:02d}_hora'),'Continuar')
        elif 'Não lembro' in texts: tap(n,'Não lembro')
        else:
            if any('Pesquisar alternativas de percurso' in t for t in texts):
                print('Limite: pesquisa real depende de servidor autorizado',flush=True)
                break
            raise AssertionError('Fluxo chegou a etapa sem resposta automatizada: '+repr(texts))
    else: raise AssertionError('Fluxo excedeu número de etapas')
finally:
    pathlib.Path('qa/logcat.txt').write_bytes(adb('logcat','-d','-t','3000'))
