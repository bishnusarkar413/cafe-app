package com.mummysredcafe.delivery

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.TextView

/** Address-picker pin drawing (no image files needed). */
object MapIcons {
    private fun paint(color: Int, style: Paint.Style = Paint.Style.FILL, width: Float = 0f) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; this.style = style; strokeWidth = width; strokeJoin = Paint.Join.ROUND
    }

    /** Teardrop pin. house=true draws a home icon inside; false draws a plain dot (address picker). */
    fun pinBitmap(ctx: android.content.Context, color: Int = Color.rgb(15, 157, 88), house: Boolean = true): Bitmap {
        val d = ctx.resources.displayMetrics.density
        val w = (40 * d).toInt()
        val h = (54 * d).toInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = w / 2f
        val r = 16f * d
        val cy = r + 3f * d
        val tip = h - 2f * d
        fun body(p: Paint) {
            c.drawCircle(cx, cy, r, p)
            val tri = Path().apply {
                moveTo(cx - r * 0.82f, cy + r * 0.55f)
                lineTo(cx + r * 0.82f, cy + r * 0.55f)
                lineTo(cx, tip)
                close()
            }
            c.drawPath(tri, p)
        }
        body(paint(Color.WHITE, Paint.Style.FILL_AND_STROKE, 5f * d))
        body(paint(color))
        val white = paint(Color.WHITE)
        if (house) {
            val s = r * 0.52f
            val roof = Path().apply {
                moveTo(cx - s * 1.25f, cy - s * 0.05f)
                lineTo(cx, cy - s * 1.2f)
                lineTo(cx + s * 1.25f, cy - s * 0.05f)
                close()
            }
            c.drawPath(roof, white)
            c.drawRect(RectF(cx - s * 0.8f, cy - s * 0.05f, cx + s * 0.8f, cy + s * 0.95f), white)
            c.drawRect(RectF(cx - s * 0.2f, cy + s * 0.35f, cx + s * 0.2f, cy + s * 0.95f), paint(color))
        } else {
            c.drawCircle(cx, cy, r * 0.38f, white)
        }
        return bmp
    }
}

/**
 * 100% free map (no API key, no billing): MapLibre GL JS + OpenFreeMap vector tiles (3D buildings)
 * + Esri World Imagery for satellite. Normal / Satellite, 3D tilt, rotating rider arrow,
 * road route (OSRM) with distance + ETA.
 */
@SuppressLint("SetJavaScriptEnabled")
class CafeMapView(private val act: Activity, showFocus: Boolean = true) : FrameLayout(act) {
    private val d = resources.displayMetrics.density
    private val ui = Handler(Looper.getMainLooper())
    private val web = WebView(act)
    private var destroyed = false
    private var pageReady = false
    private val pending = mutableListOf<String>()
    private var sat = false
    private var tilt = false

    /** Called when the map stops moving (used by the delivery-address picker). */
    var onCenterChanged: ((Double, Double) -> Unit)? = null

    private val infoCard: TextView
    private val btnLayer: TextView
    private val btn3d: TextView
    private val btnFocus: TextView?

    inner class Bridge {
        @JavascriptInterface fun ready() { ui.post { if (destroyed) return@post; pageReady = true; pending.forEach { web.evaluateJavascript(it, null) }; pending.clear() } }
        @JavascriptInterface fun center(lat: Double, lon: Double) { ui.post { if (!destroyed) onCenterChanged?.invoke(lat, lon) } }
        @JavascriptInterface fun info(t: String) { ui.post { if (!destroyed) setInfo(t) } }
    }

    init {
        setBackgroundColor(Color.rgb(230, 232, 238))
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.setBackgroundColor(Color.rgb(230, 232, 238))
        web.webViewClient = WebViewClient()
        web.addJavascriptInterface(Bridge(), "Android")
        addView(web, LayoutParams(-1, -1))

        btnLayer = roundButton("SAT") { sat = !sat; js("setSat($sat)"); styleButtons() }
        btn3d = roundButton("3D") { tilt = !tilt; js("set3d($tilt)"); styleButtons() }
        addView(btnLayer, buttonParams(10))
        addView(btn3d, buttonParams(62))
        btnFocus = if (showFocus) roundButton("◎") { recenter() } else null
        btnFocus?.let { addView(it, buttonParams(114)) }

        infoCard = TextView(act).apply {
            setTextColor(Color.rgb(32, 33, 36)); textSize = 15f; setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER; visibility = View.GONE
            setPadding((16 * d).toInt(), (10 * d).toInt(), (16 * d).toInt(), (10 * d).toInt())
            background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = 18 * d; setStroke(1, Color.rgb(208, 208, 208)) }
            elevation = 6 * d
        }
        addView(infoCard, LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = (14 * d).toInt() })
        styleButtons()
        js("setLang('${Lang.current}')")
        web.loadDataWithBaseURL("https://unpkg.com/", PAGE, "text/html", "UTF-8", null)
    }

    private fun buttonParams(topDp: Int) =
        LayoutParams((44 * d).toInt(), (44 * d).toInt(), Gravity.TOP or Gravity.END).apply {
            topMargin = (topDp * d).toInt(); rightMargin = (10 * d).toInt()
        }

    private fun roundButton(label: String, action: () -> Unit) = TextView(act).apply {
        text = label; textSize = 12f; gravity = Gravity.CENTER
        setTypeface(Typeface.DEFAULT, Typeface.BOLD); elevation = 6 * d
        setOnClickListener { action() }
    }

    private fun styleButtons() {
        fun look(v: TextView, active: Boolean) {
            v.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (active) Color.rgb(26, 115, 232) else Color.WHITE)
                setStroke(1, Color.rgb(208, 208, 208))
            }
            v.setTextColor(if (active) Color.WHITE else Color.rgb(60, 64, 67))
        }
        btnLayer.text = if (sat) "MAP" else "SAT"
        btn3d.text = if (tilt) "2D" else "3D"
        look(btnLayer, sat); look(btn3d, tilt)
        btnFocus?.let { look(it, false) }
    }

    private fun js(code: String) {
        if (destroyed) return
        if (pageReady) web.evaluateJavascript(code, null) else pending.add(code)
    }

    private fun valid(lat: Double, lon: Double) =
        lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0

    fun setInfo(textValue: String) {
        infoCard.text = textValue
        infoCard.visibility = if (textValue.isBlank()) View.GONE else View.VISIBLE
    }

    fun moveTo(lat: Double, lon: Double, zoom: Float, animate: Boolean) { if (valid(lat, lon)) js("moveTo($lat,$lon,$zoom,$animate)") }
    fun setCustomer(lat: Double, lon: Double, title: String? = null) { if (valid(lat, lon)) js("setCustomer($lat,$lon)") }
    fun setRider(lat: Double, lon: Double) { if (valid(lat, lon)) js("setRider($lat,$lon)") }
    /** Cafe (shop) marker; with a rider it also draws the path already covered from the shop. */
    fun setShop(lat: Double, lon: Double) { if (valid(lat, lon)) js("setShop($lat,$lon)") }
    /** Blue "my location" dot. */
    fun setMe(lat: Double, lon: Double) { if (valid(lat, lon)) js("setMe($lat,$lon)") }
    fun recenter() { js("recenter()") }

    fun onActivityStart() { }
    fun onActivityStop() { }
    fun onActivityResume() { if (!destroyed) web.onResume() }
    fun onActivityPause() { if (!destroyed) web.onPause() }

    fun destroy() {
        if (destroyed) return
        destroyed = true
        ui.removeCallbacksAndMessages(null)
        pending.clear()
        try { web.removeJavascriptInterface("Android") } catch (_: Exception) { }
        removeView(web)
        web.stopLoading()
        web.destroy()
    }

    companion object {
        private const val PAGE = """<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1">
<link rel="stylesheet" href="https://unpkg.com/maplibre-gl@4.7.1/dist/maplibre-gl.css"/>
<style>
html,body,#map{height:100%;margin:0;background:#e6e8ee}
.maplibregl-ctrl-attrib{font-size:9px}
.rd{width:56px;height:56px;position:relative}
.rd i{position:absolute;left:0;top:0;width:56px;height:56px;border-radius:50%;background:rgba(217,48,37,.22);animation:pu 1.8s infinite}
.rd svg{position:absolute;left:8px;top:8px;filter:drop-shadow(0 1px 2px rgba(0,0,0,.45))}
@keyframes pu{0%{transform:scale(.6);opacity:1}100%{transform:scale(1.25);opacity:0}}
.shop{width:40px;height:40px;border-radius:50%;background:#fff;border:3px solid #f9a825;display:flex;align-items:center;justify-content:center;font-size:21px;box-shadow:0 2px 5px rgba(0,0,0,.4)}
.me{width:18px;height:18px;border-radius:50%;background:#1a73e8;border:3px solid #fff;box-shadow:0 0 0 6px rgba(26,115,232,.25)}
.err{font:600 14px sans-serif;color:#3c4043;text-align:center;padding:40px 24px}
</style>
<script src="https://unpkg.com/maplibre-gl@4.7.1/dist/maplibre-gl.js"></script></head>
<body><div id="map"></div><script>
if(typeof maplibregl==='undefined'){document.getElementById('map').innerHTML='<div class="err">Map लोड नहीं हुआ। Internet चेक करके फिर खोलें।</div>';}
else{
var map=new maplibregl.Map({container:'map',style:'https://tiles.openfreemap.org/styles/liberty',center:[79,22],zoom:4,maxPitch:75,attributionControl:{compact:true}});
var shop=null,sLL=null,lang='hi',trvKm=0,remKm=0,remDur=null,rider=null,cust=null,me=null,rLL=null,cLL=null,heading=0,fitted=false,busy=false,last=0,anim=null,orig={},sat=false;
var OURS={sat:1,'route-casing':1,'route-line':1,'trail-casing':1,'trail-line':1};
function ok(a,b){return isFinite(a)&&isFinite(b)&&Math.abs(a)<=90&&Math.abs(b)<=180;}
function rad(x){return x*Math.PI/180;}
function dist(p,q){var R=6371000,dl=rad(q[1]-p[1]),dn=rad(q[0]-p[0]);var a=Math.sin(dl/2)*Math.sin(dl/2)+Math.cos(rad(p[1]))*Math.cos(rad(q[1]))*Math.sin(dn/2)*Math.sin(dn/2);return 2*R*Math.asin(Math.sqrt(a));}
function brg(p,q){var l1=rad(p[1]),l2=rad(q[1]),dn=rad(q[0]-p[0]);var y=Math.sin(dn)*Math.cos(l2),x=Math.cos(l1)*Math.sin(l2)-Math.sin(l1)*Math.cos(l2)*Math.cos(dn);return (Math.atan2(y,x)*180/Math.PI+360)%360;}
function fix(){map.resize();}
setTimeout(fix,300);setTimeout(fix,1200);
map.on('load',function(){
  var layers=map.getStyle().layers;
  layers.forEach(function(l){orig[l.id]=(l.layout&&l.layout.visibility)||'visible';});
  map.addSource('esri',{type:'raster',tiles:['https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}'],tileSize:256,maxzoom:19,attribution:'Imagery © Esri, Maxar, Earthstar Geographics'});
  map.addLayer({id:'sat',type:'raster',source:'esri',layout:{visibility:'none'}},layers[0].id);
  map.addSource('route',{type:'geojson',data:{type:'FeatureCollection',features:[]}});
  map.addSource('trail',{type:'geojson',data:{type:'FeatureCollection',features:[]}});
  map.addLayer({id:'trail-casing',type:'line',source:'trail',layout:{'line-join':'round'},paint:{'line-color':'#ffffff','line-width':9}});
  map.addLayer({id:'trail-line',type:'line',source:'trail',layout:{'line-join':'round'},paint:{'line-color':'#7b8794','line-width':5,'line-dasharray':[1.4,1.4]}});
  map.addLayer({id:'route-casing',type:'line',source:'route',layout:{'line-join':'round','line-cap':'round'},paint:{'line-color':'#ffffff','line-width':11}});
  map.addLayer({id:'route-line',type:'line',source:'route',layout:{'line-join':'round','line-cap':'round'},paint:{'line-color':'#1a73e8','line-width':6.5}});
  map.on('moveend',function(){var c=map.getCenter();Android.center(c.lat,c.lng);});
  Android.ready();
  var c=map.getCenter();Android.center(c.lat,c.lng);
});
function setSat(on){
  sat=on;
  map.setLayoutProperty('sat','visibility',on?'visible':'none');
  map.getStyle().layers.forEach(function(l){
    if(OURS[l.id]||l.type==='symbol')return;
    map.setLayoutProperty(l.id,'visibility',on?'none':(orig[l.id]||'visible'));
  });
}
function set3d(on){
  var z=map.getZoom();
  map.easeTo({pitch:on?60:0,zoom:on?Math.max(z,17):z,bearing:on?(rLL?heading:map.getBearing()):0,duration:900});
}
function moveTo(a,b,z,an){ if(an)map.easeTo({center:[b,a],zoom:z,duration:700}); else map.jumpTo({center:[b,a],zoom:z}); }
function mkRider(){var e=document.createElement('div');e.className='rd';e.innerHTML='<i></i><svg width="40" height="40" viewBox="0 0 40 40"><circle cx="20" cy="20" r="19" fill="#fff"/><circle cx="20" cy="20" r="16" fill="#d93025"/><path d="M20 8 L28 30 L20 25 L12 30 Z" fill="#fff"/></svg>';return e;}
function mkPin(){var e=document.createElement('div');e.innerHTML='<svg width="40" height="54" viewBox="0 0 40 54"><path d="M20 52 C20 52 3 33 3 20 A17 17 0 1 1 37 20 C37 33 20 52 20 52 Z" fill="#0f9d58" stroke="#fff" stroke-width="3"/><path d="M11 20 L20 11 L29 20 Z" fill="#fff"/><rect x="13.5" y="20" width="13" height="9" fill="#fff"/><rect x="18" y="23" width="4" height="6" fill="#0f9d58"/></svg>';e.style.filter='drop-shadow(0 2px 3px rgba(0,0,0,.4))';return e;}
function setCustomer(a,b){
  if(!ok(a,b))return; var p=[b,a]; cLL=p;
  if(!cust){cust=new maplibregl.Marker({element:mkPin(),anchor:'bottom'}).setLngLat(p).addTo(map);}else{cust.setLngLat(p);}
  if(!rLL&&!fitted)map.jumpTo({center:p,zoom:15});
  route();
}
function setMe(a,b){
  if(!ok(a,b))return; var p=[b,a];
  if(!me){var e=document.createElement('div');e.className='me';me=new maplibregl.Marker({element:e}).setLngLat(p).addTo(map);}else{me.setLngLat(p);}
}
function glide(from,to,r0,r1){
  if(anim)cancelAnimationFrame(anim);
  var t0=performance.now(),dr=((r1-r0+540)%360)-180;
  function step(n){var k=Math.min(1,(n-t0)/1500);rider.setLngLat([from[0]+(to[0]-from[0])*k,from[1]+(to[1]-from[1])*k]);rider.setRotation((r0+dr*k+360)%360);if(k<1)anim=requestAnimationFrame(step);}
  anim=requestAnimationFrame(step);
}
function setRider(a,b){
  if(!ok(a,b))return; var p=[b,a], h0=heading;
  if(rLL&&dist(rLL,p)>4)heading=brg(rLL,p);
  if(!rider){rider=new maplibregl.Marker({element:mkRider(),rotationAlignment:'map',pitchAlignment:'map'}).setLngLat(p).setRotation(heading).addTo(map);}
  else{glide(rLL,p,h0,heading);}
  rLL=p; route();
}
var T={en:{left:'🛵 Left the shop',at:'🏪 Still at the shop',cov:'covered',togo:'to go',eta:'about',min:'min'},
hi:{left:'🛵 दुकान से निकल चुका',at:'🏪 अभी दुकान पर है',cov:'तय किया',togo:'बाकी',eta:'लगभग',min:'मिनट'},
bn:{left:'🛵 দোকান থেকে বেরিয়েছে',at:'🏪 এখনও দোকানে আছে',cov:'এসেছে',togo:'বাকি',eta:'প্রায়',min:'মিনিট'}};
function setLang(c){lang=T[c]?c:'en';}
function setShop(a,b){
  if(!ok(a,b))return; var p=[b,a]; sLL=p;
  if(!shop){var e=document.createElement('div');e.className='shop';e.textContent='🏪';shop=new maplibregl.Marker({element:e}).setLngLat(p).addTo(map);}else{shop.setLngLat(p);}
  if(!rLL&&!cLL&&!fitted)map.jumpTo({center:p,zoom:15});
  last=0; route();
}
function route(){
  if(!rLL||!cLL||busy)return; var n=Date.now(); if(n-last<8000)return; busy=true; last=n;
  var from=rLL,to=cLL,sh=sLL;
  function osrm(a,b){
    return fetch('https://router.project-osrm.org/route/v1/driving/'+a[0]+','+a[1]+';'+b[0]+','+b[1]+'?overview=full&geometries=geojson')
     .then(function(r){return r.json();})
     .then(function(d){var rt=d.routes[0];return {c:rt.geometry.coordinates,d:rt.distance,t:rt.duration};})
     .catch(function(){return {c:[a,b],d:dist(a,b),t:null};});
  }
  var p1=osrm(from,to), p2=sh?osrm(sh,from):Promise.resolve(null);
  Promise.all([p1,p2]).then(function(rs){draw(rs[0],rs[1]);}).then(function(){busy=false;},function(){busy=false;});
}
function draw(r,t){
  var c=r.c;
  map.getSource('route').setData({type:'Feature',geometry:{type:'LineString',coordinates:c}});
  map.getSource('trail').setData(t?{type:'Feature',geometry:{type:'LineString',coordinates:t.c}}:{type:'FeatureCollection',features:[]});
  remKm=r.d/1000; remDur=r.t; trvKm=t?t.d/1000:0;
  info();
  if(!fitted&&c.length>1){fitted=true;var b=new maplibregl.LngLatBounds(c[0],c[0]);c.forEach(function(q){b.extend(q);});if(t)t.c.forEach(function(q){b.extend(q);});map.fitBounds(b,{padding:80,duration:800});}
}
function info(){
  var L=T[lang]||T.en, s='';
  var rem=remKm.toFixed(1)+' km '+L.togo+(remDur?' • '+L.eta+' '+Math.max(1,Math.round(remDur/60))+' '+L.min:'');
  if(sLL&&rLL){
    var out=dist(sLL,rLL)>150;
    s=(out?L.left+' • '+trvKm.toFixed(1)+' km '+L.cov:L.at)+'\n🏠 '+rem;
  } else { s='🛵 → 🏠  '+rem; }
  Android.info(s);
}
function recenter(){
  if(rLL&&cLL){var b=new maplibregl.LngLatBounds(rLL,rLL);b.extend(cLL);if(sLL)b.extend(sLL);map.fitBounds(b,{padding:80,duration:800});}
  else if(rLL){map.easeTo({center:rLL,zoom:17,duration:700});}
  else if(cLL){map.easeTo({center:cLL,zoom:16,duration:700});}
}
}
</script></body></html>"""
    }
}
