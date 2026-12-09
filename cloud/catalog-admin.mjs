const tables = {film:'films', series:'series', episode:'episodes'};
const labels = {film:'فیلم', series:'سریال', episode:'قسمت'};
const integer = s => typeof s==='string' && /^[1-9]\d*$/.test(s) && Number.isSafeInteger(+s);
const entryType = kind => Object.hasOwn(tables,kind);

export async function catalogAdmin(request, url, db, ctx) {
  const {html,response,escape,fields,genres,secureUrl} = ctx;
  const path=url.pathname;
  const home='<p><a href="/">پنل اصلی</a> · <a href="/admin/catalog">مدیریت فیلم و سریال</a></p>';
  const page=body=>html(home+body);
  const action=(verb,kind,id)=>`/admin/catalog/${verb}?kind=${kind}&amp;id=${id}`;
  const links=(kind,id)=>`<a href="${action('edit',kind,id)}">ویرایش</a> · <a href="${action('delete',kind,id)}">حذف</a>`;
  if(request.method==='GET' && path==='/admin/catalog') {
    const view=url.searchParams.get('view') || 'film';
    if(view!=='film' && view!=='series' && view!=='episode') return response('Invalid view',400);
    const q=(url.searchParams.get('q') || '').trim().slice(0,120);
    const after=url.searchParams.get('after') || '0';
    const parent=url.searchParams.get('series') || '';
    if((after!=='0' && !integer(after)) || (parent && !integer(parent))) return response('Invalid page',400);
    const rows = view==='film' ? await db.prepare('SELECT id,title FROM films WHERE id>? AND instr(lower(title),lower(?))>0 ORDER BY id LIMIT 26').bind(+after,q).all()
      : view==='series' ? await db.prepare('SELECT id,name FROM series WHERE id>? AND instr(lower(name),lower(?))>0 ORDER BY id LIMIT 26').bind(+after,q).all()
      : await db.prepare(`SELECT e.id,e.title,e.episode,s.name FROM episodes e JOIN series s ON s.id=e.series_id
          WHERE e.id>? AND (?=0 OR e.series_id=?) AND (instr(lower(e.title),lower(?))>0 OR instr(lower(s.name),lower(?))>0 OR cast(e.episode as text)=?) ORDER BY e.id LIMIT 26`).bind(+after,+parent,+parent,q,q,q).all();
    const entries=rows.results.slice(0,25);
    const next=entries.length===25 && rows.results.length>25 ? `<p><a href="/admin/catalog?view=${view}&amp;series=${parent}&amp;q=${encodeURIComponent(q)}&amp;after=${entries[24].id}">صفحهٔ بعد</a></p>` : '';
    return page(`<h2>مدیریت کاتالوگ: ${labels[view]}</h2><p><a href="/admin/catalog?view=film">فیلم‌ها</a> · <a href="/admin/catalog?view=series">سریال‌ها</a> · <a href="/admin/catalog?view=episode">همهٔ قسمت‌ها</a></p>
      <form method=get action=/admin/catalog><input type=hidden name=view value="${view}"><input type=hidden name=series value="${parent}"><input name=q maxlength=120 placeholder="جست‌وجو" value="${escape(q)}"><button>جست‌وجو</button></form>
      ${entries.length ? entries.map(row=>`<section><strong>${escape(row.title ?? row.name)}</strong>${view==='episode' ? ` · ${escape(row.name)} · قسمت ${row.episode}` : ''}<p>${links(view,row.id)}${view==='series' ? ` · <a href="/admin/catalog?view=episode&amp;series=${row.id}">دیدن قسمت‌ها</a>` : ''}</p></section>`).join('') : '<p>نتیجه‌ای پیدا نشد.</p>'}${next}`);
  }
  const verb=path.slice('/admin/catalog/'.length);
  if(verb!=='edit' && verb!=='delete') return response('Not found',404);
  const kind=url.searchParams.get('kind'), id=url.searchParams.get('id');
  if(!entryType(kind) || !integer(id)) return response('Invalid item',400);
  const table=tables[kind];
  const row=await db.prepare(`SELECT * FROM ${table} WHERE id=?`).bind(+id).first();
  if(!row) return response('Not found',404);
  if(request.method==='GET') {
    if(verb==='delete') return page(`<form method=post action="${action(verb,kind,id)}"><h2>حذف ${labels[kind]}: ${escape(row.title ?? row.name)}</h2><p>${kind==='series' ? 'با حذف سریال، همهٔ قسمت‌های آن هم حذف می‌شوند.' : 'این مورد از کاتالوگ حذف می‌شود.'}</p><button name=confirm value=yes>تأیید حذف</button></form>`);
    const editor=kind==='series' ? `<label>نام سریال <input name=name required maxlength=160 value="${escape(row.name)}"></label>` : `
      ${kind==='episode' ? `<label>شمارهٔ قسمت <input name=episode type=number min=1 max=100000 required value="${row.episode}"></label>` : ''}
      <label>عنوان <input name=title required maxlength=160 value="${escape(row.title)}"></label>
      <label>ژانر <select name=genre>${genres.map(v=>`<option${v===row.genre?' selected':''}>${escape(v)}</option>`).join('')}</select></label>
      <label>خلاصه <textarea name=summary required maxlength=2000>${escape(row.summary)}</textarea></label>
      <label>لینک کاور <input name=cover type=url required value="${escape(row.cover)}"></label>
      <label>لینک پخش <input name=media type=url required value="${escape(row.media)}"></label>`;
    return page(`<form method=post action="${action(verb,kind,id)}"><h2>ویرایش ${labels[kind]}</h2>${editor}<button>ذخیره</button></form>`);
  }
  if(request.method!=='POST') return response('Method not allowed',405);
  const data=await fields(); if(!data) return response('Invalid form',400);
  const back=()=>response(null,303,{Location:`/admin/catalog?view=${kind}${kind==='episode'?`&series=${row.series_id}`:''}`});
  if(verb==='delete') {
    if(data.get('confirm')!=='yes') return response('Confirmation required',400);
    if(kind==='series') await db.batch([db.prepare('DELETE FROM episodes WHERE series_id=?').bind(+id),db.prepare('DELETE FROM series WHERE id=?').bind(+id)]);
    else await db.prepare(`DELETE FROM ${table} WHERE id=?`).bind(+id).run();
    return back();
  }
  let result;
  if(kind==='series') {
    const name=data.get('name')?.trim();
    if(!name || name.length>160) return response('Invalid series name',400);
    result=await db.prepare('UPDATE OR IGNORE series SET name=? WHERE id=?').bind(name,+id).run();
  } else {
    const title=data.get('title')?.trim(), summary=data.get('summary')?.trim(), genre=data.get('genre'), cover=data.get('cover'), media=data.get('media');
    if(!title || title.length>160 || !summary || summary.length>2000 || !genres.includes(genre) || !secureUrl(cover) || !secureUrl(media)) return response('Invalid content',400);
    if(kind==='episode') {
      const episode=data.get('episode');
      if(!integer(episode) || +episode>100000) return response('Invalid episode',400);
      result=await db.prepare('UPDATE OR IGNORE episodes SET title=?,genre=?,summary=?,cover=?,media=?,episode=? WHERE id=?').bind(title,genre,summary,cover,media,+episode,+id).run();
    } else result=await db.prepare('UPDATE films SET title=?,genre=?,summary=?,cover=?,media=? WHERE id=?').bind(title,genre,summary,cover,media,+id).run();
  }
  return result.meta.changes ? back() : response('Item no longer exists or conflicts with another item',409);
}
