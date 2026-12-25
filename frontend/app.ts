
interface Ticket {id:number; title:string; priority:'P1'|'P2'|'P3'; stage:0|1|2}
interface Result {trace_id:string; error?:string}
type Version = Result & {team:string; env:string; version:string};
type Listing = Result & {items: Ticket[]};
function $<T extends string>(s:T) {
 return document.querySelector(s)! as T extends keyof HTMLElementTagNameMap ? HTMLElementTagNameMap[T] : HTMLElement;
}
async function api<T=Result>(path:string,options?:RequestInit):Promise<T>{
 const r=await fetch('./api/'+path,options), data=await r.json();
 if(!r.ok)throw Error(data.error+' · trace_id '+data.trace_id);
 return data;
}
function run(fn:()=>Promise<unknown>){return async (e?:Event)=>{e?.preventDefault();try{await fn()}catch(err){$('output').textContent=String(err)}}}
async function refresh(){
 const info=await api<Version>('version'), {items}=await api<Listing>('tickets');
 $('#meta').textContent=[info.team,info.env,'v'+info.version].join(' · ');
 $('output').textContent='显示 '+items.length+' 条，最多 200 条 · '+info.trace_id;
 $('main').replaceChildren();
 ['待处理','处理中','已完成'].forEach((name,i)=>{
   const col=document.createElement('section'), rows=items.filter(t=>t.stage===i);
   col.innerHTML='<h3>'+name+' · '+rows.length+'</h3>';
   for(const row of rows){
     const card=document.createElement('article');
     card.innerHTML='<small>'+row.priority+' / #'+row.id+'</small><p></p>';
     card.querySelector('p')!.textContent=row.title;
     if(i<2){
       const btn=document.createElement('button');btn.textContent=i?'完成':'开始处理';
       btn.onclick=run(async()=>{await api('tickets/'+row.id+'/advance/'+i,{method:'POST'});await refresh()});
       card.append(btn);
     }
     col.append(card);
   }
   $('main').append(col);
 });
}
$('form').onsubmit=run(async()=>{
 await api('tickets',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({title:$('input').value,priority:$('select').value})});
 $('input').value='';await refresh();
});
$('#reload').onclick=run(refresh);
$('#simulate').onclick=run(()=>api('simulate'));
run(refresh)();
