import { catalogAdmin } from "./catalog-admin.mjs";
const products = ['vodub_pass_1m','vodub_pass_3m','vodub_pass_6m','vodub_pass_12m'];
const genres = ['Action','Adventure','Animation','Comedy','Crime','Documentary','Drama','Family','Fantasy','History','Horror','Music','Mystery','Romance','Science Fiction','Sport','Thriller','War','Western'];
const escape = value => String(value).replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const options = values => values.map(v => `<option>${escape(v)}</option>`).join('');
const numeric = (value, min, max) => /^\d+$/.test(value ?? '') && +value >= min && +value <= max;
const validCode = code => typeof code === 'string' && /^[A-Z0-9_-]{6,40}$/.test(code);
const secureUrl = value => { try { const u = new URL(value); return u.protocol === 'https:' && !u.username && !u.password && value.length <= 2048; } catch { return false; } };
const constantMatch = (a,b) => { let diff = 0; for(let i=0;i<64;i++) diff |= a.charCodeAt(i)^b.charCodeAt(i); return diff === 0; };

export async function control(request, env, url, {hash, random, cookie, getCookie, response}, automation = false) {
  const path = url.pathname, method = request.method;
  const now = Math.floor(Date.now()/1000);
  const Db = env.DB;
  const json = (body,status=200) => response(JSON.stringify(body),status,{'Content-Type':'application/json; charset=utf-8'});
  const policy = () => Db.prepare('SELECT min_build, label FROM release_policy WHERE id=1').first();
  const html = body => response(`<!doctype html><html lang="fa" dir="rtl"><meta charset=utf-8><meta name=viewport content="width=device-width"><title>مدیریت VoDub</title><style>body{font:17px system-ui;background:#17191d;color:#eee;max-width:52rem;margin:auto;padding:1rem}section,form{background:#242830;padding:1rem;margin:1rem 0;border-radius:1rem}input,select,textarea,button{padding:.6rem;margin:.25rem;max-width:95%} a{color:#aef}</style><h1>مدیریت VoDub</h1>${body}</html>`,200,{'Content-Type':'text/html; charset=utf-8','Referrer-Policy':'same-origin','Content-Security-Policy':"default-src 'none'; style-src 'unsafe-inline'; frame-ancestors 'none'; base-uri 'none'; form-action 'self'"});
  async function fields() {
    if (!request.headers.get('Content-Type')?.startsWith('application/x-www-form-urlencoded')) return null;
    const reader = request.body?.getReader(); if (!reader) return null;
    let size=0, body=''; const decoder = new TextDecoder();
    while(true) { const {done,value}=await reader.read(); if(done) break; size+=value.length; if(size>8192){await reader.cancel();return null;} body+=decoder.decode(value,{stream:true}); }
    return new URLSearchParams(body+decoder.decode());
  }
  if (path==='/api/automation') {
    const routes={list:'/admin/catalog',add:'/admin/film',edit:'/admin/catalog/edit',delete:'/admin/catalog/delete',update:'/admin/update',gift:'/admin/coupon',delete_gift:'/admin/coupon/delete'};
    if(method==='GET') return json({version:1, endpoint:'/api/automation', method:'POST', content_type:'application/x-www-form-urlencoded',
      auth:'Authorization: Bearer <scope token>; keep in the automation platform secret vault',
      actions:{list:{query:'kind=film|series|episode, after=0; returns at most 25 items and next cursor'},add:{kind:'film or episode',fields:'title, genre, summary, cover, media; episode also needs episode, series (numeric id or new), series_name if new'},
        edit:{query:'kind=film|series|episode&id=ID',fields:'film/episode: title, genre, summary, cover, media, episode if applicable; series: name'},
        delete:{query:'kind=film|series|episode&id=ID',fields:'confirm=yes; deletes all episodes when kind=series'},
        update:{fields:'build (exact Android versionCode; 0 disables enforcement)'},
        gift:{fields:'code, sku, uses, hours'},delete_gift:{fields:'key (SHA-256 of uppercase code)'}}, genres, products,
      usage:'Use ?action=ACTION. Separate catalog, deletion, update and gift credentials. Do not retry a write blindly after an ambiguous response.'});
    if(method!=='POST') return json({error:'method_not_allowed'},405);
    const action=url.searchParams.get('action');
    if(!Object.hasOwn(routes,action)) return json({error:'invalid_action'},400);
    const secret=action==='update' ? env.AUTOMATION_UPDATE_TOKEN : action==='gift'||action==='delete_gift' ? env.AUTOMATION_GIFT_TOKEN : action==='delete' ? env.AUTOMATION_DELETE_TOKEN : env.AUTOMATION_CATALOG_TOKEN;
    const token=/^Bearer ([a-f0-9]{64})$/.exec(request.headers.get('Authorization') || '')?.[1];
    if(!token || !/^[a-f0-9]{64}$/.test(secret || '') || !constantMatch(await hash(token),await hash(secret))) return json({error:'unauthorized'},401);
    if(action==='list') {
      const kind=url.searchParams.get('kind') || 'film', after=url.searchParams.get('after') || '0';
      const tables={film:'films',series:'series',episode:'episodes'};
      if(!Object.hasOwn(tables,kind)||!numeric(after,0,Number.MAX_SAFE_INTEGER)) return json({error:'invalid_filter'},400);
      const {results}=await Db.prepare(`SELECT * FROM ${tables[kind]} WHERE id>? ORDER BY id LIMIT 26`).bind(+after).all();
      return json({items:results.slice(0,25),next:results.length>25?results[24].id:null});
    }
    const target=new URL(routes[action],url.origin);
    for(const name of ['kind','id']) if(url.searchParams.has(name)) target.searchParams.set(name,url.searchParams.get(name));
    const result=await control(request,env,target,{hash,random,cookie,getCookie,response},true);
    return result.status===303 ? json({ok:true}) : json({error:await result.text()},result.status);
  }
  if (method==='GET' && path==='/api/update') return json({...(await policy() || {min_build:0,label:''}), exact:true});
  if (path==='/api/films' || path==='/api/coupons/check' || path==='/api/coupons/redeem' || path==='/api/entitlement' || path==='/api/profile') {
    const current=await policy(), build=request.headers.get('X-VoDub-Build');
    if (current?.min_build > 0 && (!numeric(build,1,2147483647) || +build!==current.min_build)) return json({error:'update_required',...current},426);
    const bearer = /^Bearer ([a-f0-9]{64})$/.exec(request.headers.get('Authorization') || '');
    const account = bearer && await Db.prepare('SELECT google_sub FROM sessions WHERE session_hash=? AND expires>?').bind(await hash(bearer[1]),now).first();
    if (!account) return json({error:'unauthorized'},401);
    const entitlement = () => Db.prepare('SELECT expires FROM entitlements WHERE google_sub=?').bind(account.google_sub).first();
    if(path==='/api/profile' && method==='GET') {
      const {results}=await Db.prepare('SELECT sku FROM voice_entitlements WHERE google_sub=? ORDER BY sku LIMIT 100').bind(account.google_sub).all();
      return json({expires:(await entitlement())?.expires ?? 0, server_time:now, voices:results.map(row=>row.sku)});
    }
    if(path==='/api/entitlement' && method==='GET') return json({expires:(await entitlement())?.expires ?? 0, server_time:now});
    if(path==='/api/coupons/redeem' && method==='POST') {
      const form=await fields(), code=form?.get('code')?.trim().toUpperCase();
      if(!validCode(code)) return json({error:'invalid_code'},400);
      const claim=await Db.prepare(`INSERT INTO coupon_claims (code_hash,google_sub,sku,claimed)
        SELECT code_hash,?,sku,? FROM coupons WHERE code_hash=? AND expires>? AND used<max_uses AND percent=100
        AND sku IN ('vodub_pass_1m','vodub_pass_3m','vodub_pass_6m','vodub_pass_12m')
        ON CONFLICT(code_hash,google_sub) DO NOTHING RETURNING sku`).bind(account.google_sub,now,await hash(code),now).first();
      return claim ? json({sku:claim.sku,expires:(await entitlement())?.expires,server_time:now}) : json({error:'unavailable_code'},404);
    }
    if (path==='/api/films' && method==='GET') {
      const after=url.searchParams.get('after') ?? '0', genre=url.searchParams.get('genre') ?? '', q=(url.searchParams.get('q') ?? '').trim();
      if(!numeric(after,0,Number.MAX_SAFE_INTEGER) || q.length>100 || (genre && !genres.includes(genre))) return json({error:'invalid_filter'},400);
      const series=url.searchParams.get('series');
      if(series!==null) {
        if(!numeric(series,1,Number.MAX_SAFE_INTEGER)) return json({error:'invalid_series'},400);
        const {results}=await Db.prepare(`SELECT e.episode AS id,e.episode,e.title,e.genre,e.summary,e.cover,e.media,'episode' AS kind,s.name AS series FROM episodes e JOIN series s ON e.series_id=s.id WHERE s.id=? AND e.episode>? ORDER BY e.episode LIMIT 26`).bind(+series,+after).all();
        return json({films:results.slice(0,25),next:results.length>25?results[24].id:null,genres});
      }
      if(url.searchParams.get('grouped')==='1') {
        const {results}=await Db.prepare(`SELECT * FROM (
          SELECT id*2 AS id,title,genre,summary,cover,media,'film' kind,NULL series_id FROM films WHERE id>(?/2) AND (?='' OR genre=?) AND instr(lower(title),lower(?))>0
          UNION ALL
          SELECT s.id*2-1,s.name,e.genre,e.summary,e.cover,NULL,'series',s.id FROM series s JOIN episodes e ON e.id=(SELECT id FROM episodes WHERE series_id=s.id ORDER BY episode LIMIT 1)
          WHERE s.id>((?+1)/2) AND EXISTS (SELECT 1 FROM episodes x WHERE x.series_id=s.id AND (?='' OR x.genre=?) AND (instr(lower(s.name),lower(?))>0 OR instr(lower(x.title),lower(?))>0))
        ) ORDER BY id LIMIT 26`).bind(+after,genre,genre,q,+after,genre,genre,q,q).all();
        return json({films:results.slice(0,25),next:results.length>25?results[24].id:null,genres});
      }
      const {results}=await Db.prepare(`SELECT * FROM (
        SELECT id*2 AS id,title,genre,summary,cover,media,'film' AS kind,NULL AS series,NULL AS episode FROM films WHERE id>(?/2)
        UNION ALL
        SELECT e.id*2-1,e.title,e.genre,e.summary,e.cover,e.media,'episode',s.name,e.episode FROM episodes e JOIN series s ON s.id=e.series_id WHERE e.id>((?+1)/2)
        ) WHERE (?='' OR genre=?) AND (instr(lower(title),lower(?))>0 OR instr(lower(coalesce(series,'')),lower(?))>0) ORDER BY id LIMIT 25`).bind(+after,+after,genre,genre,q,q).all();
      return json({films:results, next:results.length===25 ? results[24].id : null, genres});
    }
    if (path==='/api/coupons/check' && method==='POST') {
      const form=await fields(), code=form?.get('code')?.trim().toUpperCase();
      if(!validCode(code)) return json({error:'invalid_code'},400);
      const coupon=await Db.prepare('SELECT sku,percent,expires FROM coupons WHERE code_hash=? AND expires>? AND used<max_uses').bind(await hash(code),now).first();
      // Lookup never consumes a slot or grants access. The payment verifier must apply the discount atomically.
      return coupon ? json({...coupon,redeemable:false}) : json({error:'unavailable_code'},404);
    }
    return json({error:'method_not_allowed'},405);
  }
  if(path!=='/' && !path.startsWith('/admin/')) return null;
  if(!automation && (!env.ADMIN_PASSWORD || env.ADMIN_PASSWORD.length<24)) return response('Admin is not configured',503);
  const redirect = headers => response(null,303,{Location:'/',...headers});
  const token=getCookie(request,'admin');
  const active=automation || typeof token==='string' && /^[a-f0-9]{64}$/.test(token) && await Db.prepare('SELECT 1 FROM admin_sessions WHERE token_hash=? AND expires>?').bind(await hash(token),now).first();
  if(path==='/admin/catalog' || path.startsWith('/admin/catalog/')) {
    if(!active) return response('Unauthorized',401);
    if(!automation && method==='POST' && request.headers.get('Origin')!==url.origin) return response('Forbidden',403);
    return catalogAdmin(request,url,Db,{html,response,escape,fields,genres,secureUrl});
  }
  if(method==='POST') {
    if(!automation && request.headers.get('Origin')!==url.origin) return response('Forbidden',403);
    const data=await fields(); if(!data) return response('Invalid form',400);
    if(path==='/admin/login') {
      if(active) return redirect();
      const ip=request.headers.get('CF-Connecting-IP'); if(!ip) return response('Unavailable',503);
      const key=await hash(`${env.ADMIN_PASSWORD}:${ip}`);
      const limit=await Db.prepare(`INSERT INTO admin_attempts VALUES (?,1,?) ON CONFLICT(ip_hash) DO UPDATE SET tries=CASE WHEN expires<=? THEN 1 ELSE tries+1 END,expires=CASE WHEN expires<=? OR tries=4 THEN excluded.expires ELSE expires END WHERE expires<=? OR tries<5 RETURNING tries`).bind(key,now+1800,now,now,now).first();
      if(!limit) return response('Try again later',429,{'Retry-After':'1800'});
      if(!constantMatch(await hash(data.get('password') ?? ''),await hash(env.ADMIN_PASSWORD))) {
        return response('Invalid credentials',401);
      }
      const fresh=random();
      await Db.batch([Db.prepare('DELETE FROM admin_sessions WHERE expires<=?').bind(now),Db.prepare('DELETE FROM admin_attempts WHERE ip_hash=? OR expires<=?').bind(key,now),Db.prepare('INSERT INTO admin_sessions VALUES (?,?)').bind(await hash(fresh),now+1800)]);
      return redirect({'Set-Cookie':cookie('admin',fresh,1800)});
    }
    if(!active) return response('Unauthorized',401);
    if(path==='/admin/logout') {
      await Db.prepare('DELETE FROM admin_sessions WHERE token_hash=?').bind(await hash(token)).run();
      return redirect({'Set-Cookie':cookie('admin','',0)});
    }
    if(path==='/admin/update') {
      const build=data.get('build'), label=build;
      if(!numeric(build,0,2147483647)) return response('Invalid version',400);
      await Db.prepare('INSERT INTO release_policy VALUES (1,?,?) ON CONFLICT(id) DO UPDATE SET min_build=excluded.min_build,label=excluded.label').bind(+build,label).run();
    } else if(path==='/admin/coupon') {
      const code=data.get('code')?.trim().toUpperCase(), sku=data.get('sku'), percent=100, uses=data.get('uses'), hours=data.get('hours');
      if(!validCode(code)||!products.includes(sku)||!numeric(uses,1,100000)||!numeric(hours,1,8760)) return response('Invalid coupon',400);
      const result=await Db.prepare('INSERT INTO coupons (code_hash,hint,sku,percent,max_uses,expires) VALUES (?,?,?,?,?,?) ON CONFLICT(code_hash) DO NOTHING').bind(await hash(code),code.slice(-4),sku,+percent,+uses,now+3600*+hours).run();
      if(!result.meta.changes) return response('Code already exists',409);
    } else if(path==='/admin/coupon/delete') {
      const key=data.get('key'); if(!/^[a-f0-9]{64}$/.test(key ?? '')) return response('Invalid code',400);
      await Db.prepare('DELETE FROM coupons WHERE code_hash=?').bind(key).run();
    } else if(path==='/admin/film') {
      const title=data.get('title')?.trim(), summary=data.get('summary')?.trim(), genre=data.get('genre'), cover=data.get('cover'), media=data.get('media');
      if(!title||title.length>160||!summary||summary.length>2000||!genres.includes(genre)||!secureUrl(cover)||!secureUrl(media)) return response('Invalid film',400);
      if(data.get('kind')==='episode') {
        const episode=data.get('episode'), choice=data.get('series');
        if(!numeric(episode,1,100000)) return response('Invalid episode',400);
        let result;
        if(choice==='new') {
          const name=data.get('series_name')?.trim();
          if(!name || name.length>160) return response('Invalid series name',400);
          [,result]=await Db.batch([
            Db.prepare('INSERT INTO series(name) VALUES (?) ON CONFLICT(name) DO NOTHING').bind(name),
            Db.prepare('INSERT INTO episodes (series_id,episode,title,genre,summary,cover,media) SELECT id,?,?,?,?,?,? FROM series WHERE name=? ON CONFLICT(series_id,episode) DO NOTHING').bind(+episode,title,genre,summary,cover,media,name),
          ]);
        } else {
          if(!numeric(choice,1,Number.MAX_SAFE_INTEGER)) return response('Invalid series',400);
          result=await Db.prepare('INSERT INTO episodes (series_id,episode,title,genre,summary,cover,media) SELECT id,?,?,?,?,?,? FROM series WHERE id=? ON CONFLICT(series_id,episode) DO NOTHING').bind(+episode,title,genre,summary,cover,media,+choice).run();
        }
        if(!result.meta.changes) return response('Series missing or episode already exists',409);
      } else if(data.get('kind')==='film') {
        await Db.prepare('INSERT INTO films (title,genre,summary,cover,media) VALUES (?,?,?,?,?)').bind(title,genre,summary,cover,media).run();
      } else return response('Invalid content type',400);
    } else return response('Not found',404);
    return redirect();
  }
  if(method!=='GET' || path!=='/') return response('Not found',404);
  if(!active) return html('<form method=post action=/admin/login><label>رمز مدیریت <input type=password name=password required autocomplete=current-password></label><button>ورود</button></form>');
  const current=await policy();
  const {results:coupons}=await Db.prepare('SELECT * FROM coupons ORDER BY expires DESC LIMIT 100').all();
  const episodeMode=url.searchParams.get('mode')==='episode';
  const newSeries=episodeMode && url.searchParams.get('series')==='new';
  const {results:series}=episodeMode ? await Db.prepare('SELECT id,name FROM series ORDER BY name').all() : {results:[]};
  return html(`<form method=post action=/admin/logout><button>خروج</button></form>
  <form method=post action=/admin/update><h2>آپدیت</h2><label>نسخهٔ مجاز (versionCode؛ صفر یعنی غیرفعال) <input name=build type=number min=0 value="${current?.min_build ?? 0}" required></label><button>ذخیره</button></form>
  <form method=post action=/admin/coupon><h2>تخفیف‌ها</h2><select name=sku>${options(products)}</select><input name=code placeholder="کد" required><p>هدیهٔ اشتراک کامل، بدون پرداخت</p><input name=uses type=number min=1 placeholder="تعداد استفاده" required><input name=hours type=number min=1 placeholder="اعتبار به ساعت" required><button>افزودن</button></form>
  ${coupons.map(c=>`<form method=post action=/admin/coupon/delete>…${escape(c.hint)} · ${escape(c.sku)} · ${c.percent}% · ${c.used}/${c.max_uses} · ${new Date(c.expires*1000).toISOString()}<input type=hidden name=key value="${escape(c.code_hash)}"><button>حذف</button></form>`).join('')}
  <section><h2>فیلم و سریال</h2><p><a href="/admin/catalog">جست‌وجو، ویرایش و حذف فیلم و سریال</a></p><a href="/">فیلم</a> · <a href="/?mode=episode">قسمت سریال</a>${episodeMode ? ' · <a href="/?mode=episode&amp;series=new">سریال جدید</a>' : ''}</section>
  <form method=post action=/admin/film><input type=hidden name=kind value="${episodeMode?'episode':'film'}">
  ${episodeMode ? `<label>سریال ${newSeries ? '<input type=hidden name=series value=new><input name=series_name placeholder="نام سریال جدید" required>' : `<select name=series required><option value="">انتخاب سریال</option>${series.map(s=>`<option value="${s.id}">${escape(s.name)}</option>`).join('')}</select>`}</label><label>شمارهٔ قسمت <input name=episode type=number min=1 required></label>` : ''}<input name=title placeholder="عنوان" required><select name=genre>${options(genres)}</select><textarea name=summary placeholder="خلاصه" required></textarea><input type=url name=cover placeholder="لینک HTTPS کاور" required><input type=url name=media placeholder="لینک HTTPS فیلم" required><button>افزودن</button></form>`);
}
