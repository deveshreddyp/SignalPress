const choices=[['Hill train','Backwaters','City arch'],['Saffron','Lagoon','Mulberry'],['Wish you were here','See you soon','Hello from home']]
const palettes=[['#192e40','#e85432','#efad36','#fceac0'],['#092f42','#007f76','#88cbba','#fff0cf'],['#391935','#b82c5c','#f2a69a','#fff0cd']]
function printArt([scene,ink,phrase]){
 const [a,b,c,p]=palettes[ink]
 const path=(d,f=a)=>'<path d="'+d+'" fill="'+f+'"/>'
 const circle=(x,y,r,f=a)=>'<circle cx="'+x+'" cy="'+y+'" r="'+r+'" fill="'+f+'"/>'
 const box=(x,y,w,h,f=a)=>'<rect x="'+x+'" y="'+y+'" width="'+w+'" height="'+h+'" fill="'+f+'"/>'
 const group=(x,y,s,g)=>'<g transform="translate('+x+' '+y+') scale('+s+')">'+g+'</g>'
 const many=(n,fn)=>Array.from({length:n},(_,i)=>fn(i)).join('')
 const bird=path('M0 4Q11 -4 21 6Q37 -3 43 4Q32 3 21 12Q10 3 0 4Z')
 const pine=path('M0 0L-24 60H-12L-33 98H-7V122H7V98H33L12 60H24Z')
 const palm=path('M0 0Q20 90 -18 174H-37Q7 83 -5 2Q-63 -3 -87 55Q-86 2 -30 -8Q-83 -26 -109 -6Q-79 -53 -14 -20Q-52 -58 -92 -59Q-45 -76 -5 -36Q17 -105 65 -85Q18 -76 12 -23Q83 -73 116 -29Q67 -41 34 -13Q101 -11 100 43Q66 1 13 3Q69 31 42 79Q46 31 0 0')
 let graphic=box(0,0,900,525,c)+circle(scene===1?385:610,166,123,b)
 graphic+=many(14,i=>box(15+(i*143)%760,25+i*14,35+(i*29)%140,2.2,p))
 if(scene===0){
   graphic+=path('M0 241L185 65L315 216L400 142L562 284L735 208L900 309V510H0Z',p)
   graphic+=path('M0 273L178 120L129 233L196 199L335 282L406 175L388 244L453 238L603 337L815 192L900 254V510H0Z',b)
   graphic+=path('M0 293Q185 203 408 345Q617 219 900 293V520H0Z',a)
   graphic+=many(13,i=>group(25+(i*73)%890,260+Math.sin(i*.97)*26,.32+(i%3)*.14,pine))
   graphic+=path('M0 330Q280 279 450 410Q650 310 900 360V520H0Z',c)
   graphic+=path('M0 404H900V530H0Z',a)+many(7,i=>path('M'+(i*133+6)+' 520v-36a51 51 0 0 1 102 0v36Z',p))
   graphic+=box(0,398,900,4,p)+many(3,i=>group(165+128*i,340,1,box(0,5,121,45)+box(-3,0,127,6)+many(5,k=>box(10+k*21,13,13,16,p))+box(0,37,121,4,b)+circle(17,52,9)+circle(103,52,9)))
   graphic+=group(548,315,1,box(0,10,76,71)+box(-7,6,90,7)+box(15,22,32,23,p)+box(68,35,86,46)+box(120,10,20,35)+box(115,4,30,12)+circle(26,73,17)+circle(111,73,17)+circle(26,73,8,b)+circle(111,73,8,b))
   graphic+=many(6,i=>circle(677-i*i*6,302-i*23,8+i*3,p))
   graphic+=group(79,231,2.6,pine)+group(834,277,2,pine)+group(762,77,1,bird)+group(707,119,.77,bird)
 }else if(scene===1){
   graphic+=path('M0 346Q220 225 400 330Q650 225 900 270V450H0Z',b)+box(0,337,900,190,p)
   graphic+=many(52,i=>box((i*173)%895,343+(i*23)%170,38+(i*7)%107,3,i%3?c:b))
   graphic+=group(157,102,1.6,palm)+group(30,205,.92,palm)+group(809,170,1.23,palm)+group(740,232,.72,palm)
   graphic+=path('M0 311Q210 294 280 347H0ZM900 293Q740 288 639 333H900Z')
   graphic+=path('M243 365Q395 413 670 372L627 412H309Z')+path('M462 351L466 92L620 350Z',p)+path('M450 363L451 153L307 352Z',a)+box(455,83,6,301)+path('M459 85L388 106L460 121Z',b)
   graphic+=many(4,i=>group(598+i*50,155-i*24,.65+i*.12,bird))+path('M0 450L248 515H0ZM900 424L620 520H900Z')
 }else{
   graphic+=box(0,345,900,175,b)+many(15,i=>box(i*65,245+(i*67)%106,60,180,a))
   graphic+=box(112,195,676,335,b)+box(195,147,510,361,a)+path('M181 147L450 36L719 147Z',a)+box(215,160,470,345,b)
   graphic+=many(2,i=>group(i?681:87,100,1,box(0,62,132,363)+path('M0 63Q-5 29 66 -14Q137 29 132 63Z')+box(-9,59,150,13,p)+box(60,-40,10,50)+many(4,j=>box(22+j*25,90,13,38,p))+box(14,153,104,245,b)+box(54,186,21,102)))
   graphic+=path('M287 510V344 Q286 245 450 180 Q614 245 613 344V510Z')+path('M318 510V350Q316 257 450 215Q584 257 582 350V510Z',p)+circle(450,342,66,c)
   graphic+=box(0,424,900,95)+many(5,i=>box(190-i*40,434+17*i,520+i*80,4,c))
   graphic+=group(36,310,1.4,pine)+group(840,300,1.6,pine)+group(261,68,1,bird)
 }
 let seed=847;const rand=()=>((seed=seed*16807%2147483647)/2147483647)
 const grain=many(760,()=>circle(Math.floor(rand()*900),Math.floor(rand()*519),rand()>.45?1:2,p))
 return '<svg role="img" aria-label="'+choices[0][scene]+' · '+choices[1][ink]+' · '+choices[2][phrase]+'" xmlns="http://www.w3.org/2000/svg" viewBox="0 0 940 708" width="1880" height="1416"><rect width="940" height="708" fill="'+p+'"/><defs><clipPath id="trim"><rect width="900" height="516"/></clipPath></defs><g transform="translate(20 20)" clip-path="url(#trim)">'+graphic+'<g opacity=".37">'+grain+'</g></g><g text-anchor="middle" fill="'+a+'"><text x="470" y="625" font-family="Georgia,serif" font-size="80" font-weight="bold" letter-spacing="-3">'+choices[2][phrase]+'</text><text x="470" y="674" font-size="18" font-family="monospace" letter-spacing="5">SIGNAL PRESS   /   '+choices[0][scene].toUpperCase()+'   /   '+(scene*9+ink*3+phrase+1).toString().padStart(2,'0')+'</text></g></svg>'
}
