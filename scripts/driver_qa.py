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
    for attempt in range(7):
        candidates=[n for n in nodes if (n.get('text') or '').casefold()==text.casefold() or n.get('content-desc')==text]
        if candidates:
            x,y,X,Y=map(int,re.findall(r'\d+',candidates[0].get('bounds')))
            assert X>x and Y>y, 'Elemento sem área: '+text
            shell('input','tap',str((x+X)//2),str((y+Y)//2))
            return
        if not any(n.get('scrollable')=='true' for n in nodes): break
        bounds=next(n.get('bounds') for n in nodes if n.get('scrollable')=='true')
        x,y,X,Y=map(int,re.findall(r'\d+',bounds))
        shell('input','swipe',str((x+X)//2),str(y+(Y-y)*4//5),str(y+(Y-y)//4),'400')
        nodes=capture('scroll_'+str(int(time.time()*1000)))
    raise AssertionError('Botão ausente: '+text)
def texts(nodes): return [n.get('text','') for n in nodes]
def fill(nodes,lines):
    field=next(n for n in nodes if n.get('class')=='android.widget.EditText')
    x,y,X,Y=map(int,re.findall(r'\d+',field.get('bounds')))
    shell('input','tap',str((x+X)//2),str((y+Y)//2))
    for index,line in enumerate(lines):
        if index: shell('input','keyevent','66')
        shell('input','text',line.replace(' ','%s'))
    shell('input','keyevent','4')
def shared(msg):
    shell('am','force-stop',pkg)
    shell('am','start','-a','android.intent.action.SEND','-t','text/plain','--es','android.intent.extra.TEXT',msg,'-n',pkg+'/.MainActivity')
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
                assert 'Configurar serviços de mapas' not in texts
                if any('aguarda ativação técnica' in t for t in texts):
                    tap(n,'Pesquisar alternativas de percurso')
                    blocked=capture('12_mapas_indisponiveis')
                    assert any('Pesquisa de mapas indisponível' in t for t in [x.get('text','') for x in blocked])
                    tap(blocked,'ENTENDI')
                    print('PASS: indisponibilidade sem induzir configuração ou emitir PDF',flush=True)
                else:
                    print('PENDENTE: servidor autorizado configurado; pesquisa real exige cenário de endereço completo',flush=True)
                break
            raise AssertionError('Fluxo chegou a etapa sem resposta automatizada: '+repr(texts))
    else: raise AssertionError('Fluxo excedeu número de etapas')
    # New shared appointment; original draft remains stored.
    shared('Empresa: Teste QA\nCIA: 2\nAss: QA-002\nData: 28/11/2026\nAceite: 20:00\nVeículo: Fit\nPlaca: XYZ\nOrigem: Local A\nDestino: Local B')
    tap(capture('20_chamado'), 'Continuar')
    tap(capture('21_revisao'), 'Confirmar dados')
    tap(capture('22_extrato'), 'Tenho extrato completo')
    tap(capture('23_opcoes'), 'Colar texto')
    fill(capture('24_colar'), [
        '27/11/2026 09:00 CARRO ABC1D23 PEDAGIO OUTRA 9,00',
        '28/11/2026 21:00 CARRO ABC1D23 PEDAGIO ALFA 0,57',
        '28/11/2026 21:30 CARRO XYZ9A99 PEDAGIO OUTRA 9,00',
        '28/11/2026 22:00 CARRO ABC1D23 ESTACIONAMENTO 20,00',
        '29/11/2026 00:20 CARRO ABC1D23 PEDAGIO ALFA 0,57',
        '30/11/2026 08:00 CARRO ABC1D23 PEDAGIO OUTRA 9,00'])
    tap(capture('25_texto'), 'Importar')
    n=capture('26_veiculo')
    vehicle=next((x.get('text') for x in n if (x.get('text') or '').startswith('Confirmar ') and 'ABC1D23' in x.get('text')),None)
    assert vehicle, 'Veículo de extrato não sugerido'
    tap(n,vehicle)
    tap(capture('27_categoria'),'Passeio (2 eixos)')
    tap(capture('28_periodo'),'Retorno no dia seguinte')
    n=capture('29_selecao')
    # Screen is scrollable; the selection count may be below the initial viewport.
    def seek(nodes,needle):
        for attempt in range(8):
            found=next((x.get('text') for x in nodes if needle in (x.get('text') or '')),None)
            if found: return nodes,found
            scroll=next((x for x in nodes if x.get('scrollable')=='true'),None)
            if scroll is None: break
            x,y,X,Y=map(int,re.findall(r'\d+',scroll.get('bounds')))
            shell('input','swipe',str((x+X)//2),str(y+(Y-y)*4//5),str(y+(Y-y)//4),'400')
            nodes=capture('seek_'+str(int(time.time()*1000)))
        raise AssertionError('Texto ausente: '+needle)
    n, count=seek(n,'2 passagens candidatas')
    # Confirm both valid records, including the next day, independently of temporal heuristic.
    n, first=seek(n,'28/11 21:00')
    tap(n,first)
    n,second=seek(capture('30_primeira'),'29/11 00:20')
    tap(n,second)
    tap(capture('31_segunda'),'Confirmar passagens selecionadas')
    n=capture('32_confirmacao')
    assert any('Confirmar 2 passagens' in t for t in [x.get('text','') for x in n])
    tap(n,'Confirmar')
    n=capture('33_associado')
    assert not any('Aprovar relatório'==x.get('text') for x in n)
    print('PASS: extrato amplo importado; dois registros confirmados; emissão bloqueada antes de validação',flush=True)
finally:
    pathlib.Path('qa/logcat.txt').write_bytes(adb('logcat','-d','-t','3000'))
