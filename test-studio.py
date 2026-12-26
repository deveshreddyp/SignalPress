"""Exercise the browser UI with synthetic tilt samples only. No SDK, camera or network."""
from pathlib import Path
import os
from playwright.sync_api import sync_playwright

def exercise(page):
    # Drive the same state machine as app.js. Use a synchronous clock to keep
    # animation frames from changing the current selection during the fixture.
    return page.evaluate("""() => {
      const check=(condition,why)=>{if(!condition)throw Error(why)}
      let time=0
      function feed(angle,frames){
        for(let i=0;i<frames;i++) sample(angle,time+=40)
      }
      function stamp(side){
        feed(0,10)
        feed(side*10,15)
        check(phase==='armed','failed to arm')
        feed(0,7)
      }
      start(true)
      feed(0,10);feed(10,16)
      lost('Synthetic interruption')
      feed(0,10)
      check(!picked.length&&count===0,'dropout added a layer')
      for(let order=0;order<3;order++){
        for(let layer=0;layer<3;layer++){
          // Target selection is fixed here. This tests the game and gesture
          // interaction, not whether a person can time a real scan.
          focusIndex=goal[layer];focusChoice()
          stamp(layer===1?-1:1)
          check(picked.length===layer+1,'wrong layer count')
        }
        check(score===order+1 && !$('download').disabled,'incomplete order')
        if(order<2){focusIndex=1;focusChoice();stamp(1)}
      }
      check(count===9 && $('title').textContent==='All orders filled!','wrong final score')
      return {orders:score, layers:count, canceled:cancels}
    }""")

if __name__ == '__main__':
    with sync_playwright() as p:
        options = {'executable_path':os.environ['CHROMIUM']} if 'CHROMIUM' in os.environ else {}
        browser=p.chromium.launch(**options)
        for entry in ['index.html','android/src/main/assets/index.html']:
            page=browser.new_page(viewport={'width':390,'height':844})
            page.context.set_offline(True)
            page.goto(Path(__file__).resolve().parent.joinpath(entry).as_uri())
            print(entry,exercise(page))
            page.close()
        browser.close()
