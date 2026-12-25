// Demo data, held in memory only. A real backend replaces this object later.
const DB = {
  me: {name:'Guest', bio:'', signedIn:false},
  users: ['Sonic Panz','VibeQueen','King Melo','Rita Beats'].map((n,i)=>({id:i+1,name:n+' (demo)',role:['Music artist','Dancer','Creator','Producer'][i],follow:false,verified:false,suspended:false})),
  posts: [
    {id:1,by:'King Melo (demo)',type:'video',text:'Good vibes only #demo'},
    {id:2,by:'Sonic Panz (demo)',type:'music',text:'Dream Bigger #demo'},
    {id:3,by:'VibeQueen (demo)',type:'text',text:'Who is joining the dance challenge? #demo'}
  ].map(p=>({...p,url:'',likes:0,liked:false,saved:false,comments:[]})),
  items: {
    communities:['Ugandan Creators','Music Producers','Tech Builders'],
    opportunities:['Freelance video editor','Dancer audition','Design internship'],
    learning:['Video editing basics','Music production','Creator business'],
    events:['Online beat battle','Creator meetup'],
    marketplace:['Studio headphones','Ring light','Beat licence'],
    live:[]
  },
  joined: new Set(), messages: {}, notes: ['Welcome to NENOWA'], unread: 1, reports: [], audit: []
};
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => `&#${c.charCodeAt(0)};`);
const card = h => `<article class="card">${h}</article>`;
const btn = (a,id,label,cls='') => `<button type="button" class="${cls}" data-a="${a}" data-id="${esc(id)}">${label}</button>`;
