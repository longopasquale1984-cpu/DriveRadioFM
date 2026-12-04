"""Exercise the bundled presentation without issuing real radio commands."""
import base64
import functools
import http.server
import io
import pathlib
import shutil
import socketserver
import threading
from playwright.sync_api import sync_playwright

root = pathlib.Path(__file__).resolve().parents[1]
handler = functools.partial(http.server.SimpleHTTPRequestHandler, directory=str(root / 'app/src/main/assets'))
server = socketserver.TCPServer(('127.0.0.1', 0), handler)
threading.Thread(target=server.serve_forever, daemon=True).start()
try:
    with sync_playwright() as p:
        browser = p.chromium.launch(executable_path=shutil.which('google-chrome') or shutil.which('chromium'), headless=True, args=['--no-sandbox'])
        page = browser.new_page(viewport={'width':1024,'height':576}, device_scale_factor=1)
        errors=[]
        page.on('pageerror', lambda e: errors.append(str(e)))
        page.add_init_script("window.actions=[];window.RadioNative={action:(a,v)=>window.actions.push([a,v])}")
        page.goto('http://127.0.0.1:'+str(server.server_address[1])+'/radio/index.html')
        assert page.locator('.preset.empty').count()==6, 'No invented default presets'
        page.evaluate('''window.renderState({frequency:105300,busy:false,synced:true,status:'Anteprima · Dati di esempio',presets:[{name:'Radio 105',frequency:105300,logo:'radio105'},{name:'RDS',frequency:103000,logo:'rds'},{name:'RTL 102.5',frequency:102500,logo:'rtl'},{name:'Radio Italia',frequency:97500,logo:'radioitalia'},{name:'Virgin Radio',frequency:104500,logo:'virgin'},{name:'Radio Deejay',frequency:99000,logo:'deejay'},null,null,null,null,null,null]})''')
        page.wait_for_function("Array.from(document.querySelectorAll('img')).every(i=>i.complete&&i.naturalWidth>0)")
        assert page.locator('#mhz').inner_text()=='105.3'
        assert page.locator('.preset.active').count()==1
        assert page.locator('#app').bounding_box()['height']==576
        preview=page.screenshot(type='jpeg', quality=75)
        encoded=base64.b64encode(preview).decode()
        for i in range(0,len(encoded),4000): print('UI_PREVIEW_'+str(i//4000).zfill(4)+'='+encoded[i:i+4000])
        page.locator('[data-action=seekUp]').click()
        page.locator('[data-action=stepDown]').click()
        page.locator('[data-action=save]').click()
        page.locator('.preset').nth(1).click()
        assert page.evaluate('window.actions.slice(-4)')==[['seekUp',0],['stepDown',0],['save',0],['preset',1]]
        page.locator('#pageNext').click()
        assert page.locator('#pageLabel').inner_text()=='2 / 2'
        assert page.locator('.preset.empty').count()==6
        page.locator('.preset').first.click()
        assert page.evaluate('window.actions[window.actions.length-1]')==['editPreset',6]
        page.locator('#pagePrev').click()
        box=page.locator('.preset').first.bounding_box()
        page.mouse.move(box['x']+box['width']/2,box['y']+box['height']/2)
        page.mouse.down();page.wait_for_timeout(700);page.mouse.up()
        assert page.evaluate('window.actions[window.actions.length-1]')==['editPreset',0]
        page.locator('#dial').click(position={'x':page.locator('#dial').bounding_box()['width']/2,'y':20})
        assert page.evaluate('window.actions[window.actions.length-1]')==['tune',97800]
        page.evaluate('''window.renderState({frequency:102800,busy:false,synced:true,status:'FM · Frequenza sincronizzata',presets:[{name:'<img src=x onerror=alert(1)>',frequency:102800,logo:''},null,null,null,null,null,null,null,null,null,null,null]})''')
        assert page.locator('#mhz').inner_text()=='102.8'
        assert page.locator('#stationName img').count()==0
        before=page.evaluate('window.actions.length')
        page.evaluate('''window.renderState({frequency:102800,busy:true,synced:true,status:'Sintonizzazione…',presets:Array(12).fill(null)})''')
        page.locator('[data-action=seekUp]').click()
        assert page.evaluate('window.actions.length')==before
        page.set_viewport_size({'width':800,'height':480});page.wait_for_timeout(80)
        box=page.locator('#app').bounding_box()
        assert box['x']>=-1 and box['y']>=-1 and box['x']+box['width']<=801
        assert not errors,errors
        print('Premium UI passed: two screen sizes, all six logos, seek/step/save/presets/long-press/scale, external frequency update, busy guard and text escaping.')
        browser.close()
finally:
    server.shutdown();server.server_close()
