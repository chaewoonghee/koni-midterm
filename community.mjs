import {DatabaseSync} from 'node:sqlite';
import {createHash, randomUUID, timingSafeEqual} from 'node:crypto';
import {mkdirSync, readFileSync} from 'node:fs';
import {dirname, resolve} from 'node:path';

const languages = new Set(['ko', 'en', 'ja', 'zh-CN', 'zh-TW', 'vi']);
class ApiError extends Error { constructor(status, code) { super(code); this.status=status; } }
const digest = value => createHash('sha256').update(value).digest('hex');
const fail = (status, code) => { throw new ApiError(status, code); };
const text = (value, min, max) => typeof value==='string' && value.trim().length>=min && value.trim().length<=max && !/[\u0000-\u0008\u000b\u000c\u000e-\u001f]/u.test(value);

/** One durable anonymous author per installation secret. No private notes enter this database. */
export class CommunityStore {
  constructor(path, expressions) {
    if(path!==':memory:') mkdirSync(dirname(resolve(path)), {recursive:true});
    this.db=new DatabaseSync(path);
    this.expressions=expressions;
    this.db.exec(`PRAGMA journal_mode=WAL; PRAGMA foreign_keys=ON; PRAGMA busy_timeout=5000;
      CREATE TABLE IF NOT EXISTS authors(id TEXT PRIMARY KEY, token_hash TEXT UNIQUE NOT NULL, nickname TEXT NOT NULL);
      CREATE TABLE IF NOT EXISTS reviews(id TEXT PRIMARY KEY, kind TEXT NOT NULL, subject TEXT NOT NULL,
        title TEXT NOT NULL, address TEXT NOT NULL, author TEXT NOT NULL REFERENCES authors(id),
        text TEXT NOT NULL, rating INTEGER NOT NULL CHECK(rating BETWEEN 1 AND 5), language TEXT NOT NULL,
        updated INTEGER NOT NULL, hidden INTEGER NOT NULL DEFAULT 0, UNIQUE(kind,subject,author));
      CREATE INDEX IF NOT EXISTS review_feed ON reviews(kind,subject,hidden,updated DESC,id DESC);
      CREATE TABLE IF NOT EXISTS reports(review TEXT NOT NULL REFERENCES reviews(id) ON DELETE CASCADE,
        author TEXT NOT NULL REFERENCES authors(id), reason TEXT NOT NULL, created INTEGER NOT NULL,
        PRIMARY KEY(review,author));`);
  }
  close() { this.db.close(); }
  author(secret, create=false) {
    if(!secret || !/^[A-Za-z0-9_-]{43,128}$/.test(secret)) return create?fail(401,'unauthorized'):null;
    const hash=digest(secret);
    let author=this.db.prepare('SELECT id,nickname FROM authors WHERE token_hash=?').get(hash);
    if(!author && create) {
      const id=randomUUID();
      this.db.prepare('INSERT OR IGNORE INTO authors(id,token_hash,nickname) VALUES(?,?,?)').run(id,hash,`Traveler ${id.slice(0,6)}`);
      author=this.db.prepare('SELECT id,nickname FROM authors WHERE token_hash=?').get(hash);
    }
    return author;
  }
  subject(input) {
    if(!input || !['expression','place'].includes(input.kind) || !text(input.id,1,120)) fail(400,'invalid_subject');
    if(input.kind==='expression') {
      const title=this.expressions.get(input.id);
      if(!title) fail(400,'unknown_expression');
      return {kind:input.kind,id:input.id,title,address:''};
    }
    if(!/^kakao:[0-9]{1,30}$/.test(input.id) || !text(input.title,1,120) || !text(input.address||'',0,240)) fail(400,'invalid_subject');
    return {kind:input.kind,id:input.id,title:input.title.trim(),address:(input.address||'').trim()};
  }
  public(row, owner) {
    return row && {id:row.id,subject:{kind:row.kind,id:row.subject,title:row.title,address:row.address},
      author:row.nickname,text:row.text,rating:row.rating,language:row.language,updatedAt:row.updated,mine:row.author===owner};
  }
  list(kind, subject, secret, cursor) {
    if(!['expression','place'].includes(kind) || !text(subject,1,120)) fail(400,'invalid_subject');
    let before=Number.MAX_SAFE_INTEGER, beforeId='\uffff';
    if(cursor) {
      try { const parsed=JSON.parse(Buffer.from(cursor,'base64url').toString());
        if(!Number.isSafeInteger(parsed.updated) || typeof parsed.id!=='string' || parsed.id.length>40) throw Error();
        before=parsed.updated; beforeId=parsed.id;
      } catch { fail(400,'invalid_cursor'); }
    }
    const owner=this.author(secret)?.id;
    const rows=this.db.prepare(`SELECT r.*,a.nickname FROM reviews r JOIN authors a ON a.id=r.author
      WHERE kind=? AND subject=? AND hidden=0 AND (updated<? OR (updated=? AND r.id<?))
      ORDER BY updated DESC,r.id DESC LIMIT 21`).all(kind,subject,before,before,beforeId);
    const page=rows.slice(0,20), last=page.at(-1);
    const mine=owner?this.db.prepare(`SELECT r.*,a.nickname FROM reviews r JOIN authors a ON a.id=r.author
      WHERE kind=? AND subject=? AND author=? AND hidden=0`).get(kind,subject,owner):null;
    return {reviews:page.map(row=>this.public(row,owner)),mine:this.public(mine,owner)||null,
      cursor:rows.length>20?Buffer.from(JSON.stringify({updated:last.updated,id:last.id})).toString('base64url'):null};
  }
  publish(secret, input) {
    const subject=this.subject(input?.subject);
    if(!text(input?.text,5,500) || !Number.isInteger(input?.rating) || input.rating<1 || input.rating>5 || !languages.has(input?.language)) fail(400,'invalid_review');
    const author=this.author(secret,true);
    const prior=this.db.prepare('SELECT id,hidden FROM reviews WHERE kind=? AND subject=? AND author=?').get(subject.kind,subject.id,author.id);
    if(prior?.hidden) fail(403,'moderated');
    const id=prior?.id||randomUUID(), now=Date.now();
    this.db.prepare(`INSERT INTO reviews(id,kind,subject,title,address,author,text,rating,language,updated)
      VALUES(?,?,?,?,?,?,?,?,?,?) ON CONFLICT(kind,subject,author) DO UPDATE SET text=excluded.text,
      rating=excluded.rating,language=excluded.language,updated=excluded.updated,title=excluded.title,address=excluded.address`)
      .run(id,subject.kind,subject.id,subject.title,subject.address,author.id,input.text.trim(),input.rating,input.language,now);
    return this.public(this.db.prepare('SELECT r.*,a.nickname FROM reviews r JOIN authors a ON a.id=r.author WHERE r.id=?').get(id),author.id);
  }
  remove(secret,id) {
    const author=this.author(secret); if(!author) fail(401,'unauthorized');
    const row=this.db.prepare('SELECT author,hidden FROM reviews WHERE id=?').get(id);
    if(!row) return;
    if(row.author!==author.id) fail(403,'not_owner');
    if(row.hidden) fail(403,'moderated');
    this.db.prepare('DELETE FROM reviews WHERE id=?').run(id);
  }
  report(secret,id,reason) {
    if(!['spam','abuse','other'].includes(reason)) fail(400,'invalid_report');
    const author=this.author(secret,true), row=this.db.prepare('SELECT author FROM reviews WHERE id=? AND hidden=0').get(id);
    if(!row) fail(404,'not_found');
    if(row.author===author.id) fail(400,'own_review');
    this.db.prepare('INSERT OR IGNORE INTO reports(review,author,reason,created) VALUES(?,?,?,?)').run(id,author.id,reason,Date.now());
  }
}

async function body(req) {
  if(!(req.headers['content-type']||'').startsWith('application/json')) fail(415,'json_required');
  let size=0, chunks=[];
  for await(const chunk of req) { size+=chunk.length; if(size>8192) fail(413,'too_large'); chunks.push(chunk); }
  try { return JSON.parse(Buffer.concat(chunks).toString('utf8')); } catch { fail(400,'invalid_json'); }
}

export function communityHandler({store, databasePath=process.env.COMMUNITY_DB_PATH||'.local-data/community.sqlite',
    adminToken=process.env.COMMUNITY_ADMIN_TOKEN, clock=Date.now}={}) {
  let active=store;
  const requests=new Map();
  return async(req,res,url)=> {
    if(!url.pathname.startsWith('/api/community/')) return false;
    const send=(status,data)=> { res.writeHead(status,{'Content-Type':'application/json; charset=utf-8','Cache-Control':'no-store'}); res.end(data?JSON.stringify(data):undefined); };
    try {
      const key=req.socket.remoteAddress||'unknown', now=clock();
      for(const [ip,bucket] of requests) if(now-bucket.start>=60_000) requests.delete(ip);
      const bucket=requests.get(key)||{start:now,count:0}; bucket.count++; requests.set(key,bucket);
      if(bucket.count>120) fail(429,'rate_limited');
      active??=new CommunityStore(databasePath,new Map(JSON.parse(readFileSync(new URL('./android/adapters/src/main/assets/koni/catalog.json',import.meta.url),'utf8')).signs.map(s=>[s.id,s.ko])));
      const secret=(req.headers.authorization||'').replace(/^Bearer /,'');
      const path=url.pathname;
      if(path==='/api/community/health' && req.method==='GET') { send(200,{status:'ok'}); return true; }
      if(path==='/api/community/reviews' && req.method==='GET') { send(200,active.list(url.searchParams.get('kind'),url.searchParams.get('subject'),secret,url.searchParams.get('cursor'))); return true; }
      if(path==='/api/community/reviews' && req.method==='PUT') { send(200,{review:active.publish(secret,await body(req))}); return true; }
      const review=path.match(/^\/api\/community\/reviews\/([a-f0-9-]{36})(\/report)?$/);
      if(review && req.method==='DELETE' && !review[2]) { active.remove(secret,review[1]); send(204); return true; }
      if(review && req.method==='POST' && review[2]) { active.report(secret,review[1],(await body(req)).reason); send(204); return true; }
      if(path.startsWith('/api/community/moderation')) {
        if(!adminToken || !timingSafeEqual(Buffer.from(digest(secret)),Buffer.from(digest(adminToken)))) fail(401,'unauthorized');
        if(path==='/api/community/moderation' && req.method==='GET') {
          send(200,{reports:active.db.prepare(`SELECT r.id,r.kind,r.subject,r.text,r.hidden,COUNT(p.author) AS reports
            FROM reviews r JOIN reports p ON p.review=r.id GROUP BY r.id ORDER BY reports DESC LIMIT 100`).all()}); return true;
        }
        const item=path.match(/^\/api\/community\/moderation\/([a-f0-9-]{36})$/);
        if(item && req.method==='DELETE') { active.db.prepare('UPDATE reviews SET hidden=1 WHERE id=?').run(item[1]); send(204); return true; }
      }
      send(404,{code:'not_found'});
    } catch(error) { send(error instanceof ApiError?error.status:503,{code:error instanceof ApiError?error.message:'service_unavailable'}); }
    return true;
  };
}
