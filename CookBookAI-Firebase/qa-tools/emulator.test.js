"use strict"
const {test, before, after} = require("node:test")
const assert = require("node:assert/strict")
const fs = require("node:fs")
const {initializeTestEnvironment,assertSucceeds,assertFails} = require("@firebase/rules-unit-testing")
const {doc,setDoc,getDoc,deleteDoc,updateDoc,serverTimestamp,writeBatch,collection,query,where,getDocs,setLogLevel} = require("firebase/firestore")
const {initializeApp,deleteApp} = require("firebase-admin/app")
const {getFirestore,FieldValue,Timestamp} = require("firebase-admin/firestore")
const {run} = require("./ten")
const {processRequest} = require("../admin-backend/delete-hidden")
const local = require("node:module").createRequire(require.resolve("../admin-backend/index.js"))
let ops,worker
const execute = async (p,backup)=>processRequest(worker,p.split("/")[1],backup)
const projectId = "demo-cookbook-test"
if (process.env.FIRESTORE_EMULATOR_HOST !== "127.0.0.1:8787") {
  throw new Error("Only the local emulator at 127.0.0.1:8787 is allowed")
}
let env,app,db,admin,normal,guest
const stamp = serverTimestamp()
const id = "cloud_abcdefghij1234567890"
const recipe = {ten:"Test recipe",loai:"Món Gỏi",moTa:"",anhUrl:"",nguyenLieu:["a"],
  cacBuoc:[{tieuDe:"one",huongDan:"mix",soGiay:90}],daXoa:false,updatedBy:"chef",
  updatedAt:stamp,createdAt:stamp,thoiGian:7,khauPhan:3,doKho:"Dễ",noiBat:false}
const dish = "mon_an/"+id
const req = "yeu_cau_spark/1234567890abcdefghij"
const next = n => req.slice(0,-1)+n
const review = "danh_gia_cong_thuc/"+id+"/nguoi_dung/member"
const score = {uid:"member",tenHienThi:"QA",diem:4,nhanXet:"QA",updatedAt:stamp}
const edit = {updatedAt:stamp,updatedBy:"chef"}
const owner = {uid:"member",email:"member@example.com",createdAt:stamp,updatedAt:stamp}
const send = (client,p,v)=>setDoc(doc(client,p),v)
const update = (client,p,v)=>updateDoc(doc(client,p),v)
const read = (client,p)=>getDoc(doc(client,p))
const remove = (client,p)=>deleteDoc(doc(client,p))
before(async()=>{
  setLogLevel("silent")
  env = await initializeTestEnvironment({projectId,firestore:{host:"127.0.0.1",port:8787,
    rules:fs.readFileSync(__dirname+"/../firestore.rules","utf8")}})
  app = initializeApp({projectId})
  db = getFirestore(app)
  ops = local("firebase-admin/app").initializeApp({projectId},"ops")
  worker = local("firebase-admin/firestore").getFirestore(ops)
  await db.doc("admins/chef").set({role:"admin"})
  admin = env.authenticatedContext("chef",{email:"chef@example.com"}).firestore()
  normal = env.authenticatedContext("member",{email:owner.email}).firestore()
  guest = env.unauthenticatedContext().firestore()
})
after(async()=>{ if(env) await env.cleanup(); if(app) await deleteApp(app); if(ops) await local("firebase-admin/app").deleteApp(ops) })

test("admin rights and dish validation",async()=>{
  await assertFails(send(normal,"admins/member",{role:"admin"}))
  await assertFails(read(normal,"admins/chef"))
  await assertSucceeds(read(admin,"admins/chef"))
  await assertFails(send(normal,dish,{...recipe,updatedBy:"member"}))
  await assertFails(send(admin,dish,{...recipe,khauPhan:0}))
  await assertSucceeds(send(admin,dish,recipe))
  await assertSucceeds(read(guest,dish))
  await assertFails(update(normal,dish,{updatedAt:stamp,updatedBy:"member",daXoa:true}))
  await assertSucceeds(update(admin,dish,{...edit,thoiGian:30}))
  await assertFails(remove(admin,dish))
  await assertFails(remove(normal,dish))
  await assertFails(remove(guest,dish))
  await assertFails(send(normal,"danh_gia_cong_thuc/missing/nguoi_dung/member",score))
  await assertSucceeds(send(normal,"danh_gia_cong_thuc/nam_xao_thap_cam/nguoi_dung/member",score))
})

test("protect ownership, category, proposal approval and feedback",async()=>{
  const fb = "phan_hoi/test"
  const suggestion = "de_xuat_mon_an/test"
  await assertSucceeds(send(normal,fb,{...owner,noiDung:"Mười ký tự QA",sao:4,trangThai:"Moi"}))
  await assertSucceeds(send(normal,suggestion,{...owner,tenMon:"Gỏi",theLoai:"Món Gỏi",nguyenLieu:"a",
    lyDo:"Kiểm thử QA.",trangThai:"Cho duyet"}))
  for (const p of [fb,suggestion]) {
    await assertSucceeds(read(normal,p))
    await assertSucceeds(read(admin,p))
    await assertFails(read(guest,p))
    await assertFails(read(env.authenticatedContext("other").firestore(),p))
    await assertFails(update(normal,p,{updatedAt:stamp}))
    await assertFails(remove(admin,p))
    const c = p.split("/")[0]
    await assertSucceeds(getDocs(collection(admin,c)))
    await assertSucceeds(getDocs(query(collection(normal,c),where("uid","==","member"))))
    await assertFails(getDocs(collection(normal,c)))
  }
  await assertSucceeds(update(admin,fb,{trangThai:"Da xu ly",updatedAt:stamp}))
  const batch = writeBatch(admin)
  batch.set(doc(admin,"mon_an/cloud_1234567890abcdefghij"),recipe)
  batch.update(doc(admin,suggestion),{trangThai:"Da duyet",updatedAt:stamp})
  await assertSucceeds(batch.commit())
  const cat = {ten:"Thử",moTa:"",updatedAt:stamp}
  await assertFails(send(normal,"the_loai/abcdefghij1234567890",cat))
  await assertSucceeds(send(admin,"the_loai/abcdefghij1234567890",cat))
  await assertFails(remove(admin,"the_loai/abcdefghij1234567890"))
  await assertFails(send(admin,"the_loai/base_0",cat))
  await assertSucceeds(send(admin,"the_loai/base_0",{...cat,ten:"Món Gỏi"}))
})

test("hidden, version, no direct delete, pending review and server deletion",async()=>{
  const request = async()=>({action:"deleteDish",uid:"chef",ma:id,ten:recipe.ten,
    version:(await read(admin,dish)).data().updatedAt,createdAt:stamp})
  await assertFails(send(admin,req,await request()))
  await assertFails(send(admin,review,score))
  await assertSucceeds(send(normal,review,score))
  await assertSucceeds(update(admin,dish,{...edit,daXoa:true}))
  await assertFails(remove(admin,dish))
  await assertFails(send(normal,review,score))
  const payload = await request()
  await assertFails(send(normal,req,{...payload,uid:"member"}))
  await assertFails(send(admin,req,{...payload,version:new Date(0)}))
  await assertFails(send(admin,req,{...payload,result:"deleted"}))
  await assertSucceeds(send(admin,req,payload))
  await assertFails(read(normal,req))
  await assertFails(remove(admin,req))
  await assertFails(getDocs(collection(admin,"yeu_cau_spark")))
  await assertFails(update(admin,req,{result:"deleted"}))
  assert.equal((await execute(req)).result,"linked")
  assert.equal((await read(admin,dish)).exists(),true)
  await assertSucceeds(remove(normal,review))
  const child = db.doc(dish+"/extra/one")
  await assertFails(send(admin,child.path,{test:true}))
  await child.set({test:true})
  assert.equal((await execute(req)).result,"linked")
  assert.equal((await child.get()).exists,true)
  await child.delete()
  const {snapshot} = await execute(req)
  assert.ok(snapshot)
  await assert.rejects(execute(req,{...snapshot,path:"mon_an/other"}))
  await assertSucceeds(read(admin,dish))
  assert.equal((await execute(req,JSON.parse(JSON.stringify(snapshot)))).result,"deleted")
  assert.equal((await execute(req)).result,"deleted")
  assert.equal((await read(admin,req)).data().result,"deleted")
  assert.equal((await read(admin,dish)).exists(),false)
  await assertFails(send(normal,review,score))
  await assertFails(send(admin,dish,recipe))
  await assertFails(remove(admin,"mon_da_xoa/"+id))
  await assertSucceeds(send(normal,"danh_gia_cong_thuc/goi_muc/nguoi_dung/member",score))
})

test("ten QA only, refuse drift, extra links and replays",async()=>require("./test-ten")(db))
test("Spark category checks, hidden links, moves and stale destination",async()=>{
  const ma="abcdefghij1234567890", path="the_loai/"+ma, ten="Thử"
  const other="mon_an/cloud_1234567890abcdefghij"
  const group = async(action)=>({action,uid:"chef",ma,ten,createdAt:stamp,
     version:(await read(admin,path)).data().updatedAt})
  await assertFails(remove(normal,path))
  await assertFails(update(admin,path,{ten:"Renamed",updatedAt:stamp}))
  await assertFails(update(admin,other,{...edit,loai:ten}))
  await assertFails(update(admin,other,{...edit,loai:"Unknown",loaiId:ma}))
  await assertSucceeds(update(admin,other,{...edit,loai:ten,loaiId:ma}))
  const request = await group("deleteCategory")
  await assertFails(send(normal,next(5),{...request,uid:"member"}))
  await assertFails(send(admin,next(5),{...request,ma:"base_0",ten:"Món Gỏi"}))
  await assertSucceeds(send(admin,next(5),request))
  assert.equal((await execute(next(5))).result,"linked")
  await assertSucceeds(update(admin,other,{...edit,daXoa:true}))
  assert.equal((await execute(next(5))).result,"linked")
  await assertSucceeds(update(admin,other,{...edit,loai:"Món Xào",loaiId:""}))
  assert.equal((await read(admin,other)).data().daXoa,true)
  const rename = {...await group("renameCategory"),newName:"Món thử",moTa:"abc"}
  await assertSucceeds(send(admin,next(6),rename))
  const ready = await execute(next(6))
  assert.equal((await execute(next(6),ready.snapshot)).result,"renamed")
  assert.equal((await execute(next(5))).result,"changed")
  await assertSucceeds(send(admin,next(7),{...await group("deleteCategory"),ten:"Món thử"}))
  const deletion = await execute(next(7))
  const legacy = db.doc("mon_an/legacy")
  await legacy.set({loai:"Món thử",daXoa:true})
  assert.equal((await execute(next(7),deletion.snapshot)).result,"linked")
  await legacy.delete()
  assert.equal((await execute(next(7),deletion.snapshot)).result,"deleted")
  await assertFails(update(admin,other,{...edit,loai:"Món thử",loaiId:ma}))
  assert.equal((await read(admin,other)).data().loai,"Món Xào")
})
test("operator refuses expired requests and linked records added after preview",async()=>{
  const target = "cloud_1234567890abcdefghij"
  const record = await db.doc("mon_an/"+target).get()
  const data = {uid:"chef",action:"deleteDish",ma:target,ten:record.get("ten"),version:record.get("updatedAt")}
  await db.doc(next(8)).set({...data,createdAt:Timestamp.fromMillis(Date.now()-1000000)})
  assert.equal((await execute(next(8))).result,"expired")
  const client = (await read(admin,"mon_an/"+target)).data()
  await assertSucceeds(send(admin,next(9),{...data,version:client.updatedAt,createdAt:stamp}))
  const ready = await execute(next(9))
  assert.equal(ready.result,"ready")
  const link = db.doc("danh_gia_cong_thuc/"+target+"/nguoi_dung/other")
  await link.set({diem:4})
  assert.equal((await execute(next(9),ready.snapshot)).result,"linked")
  assert.ok((await link.get()).exists)
  await link.delete()
})
test("version changed or Admin revoked before server processing", async()=>{
  const other = "mon_an/cloud_1234567890abcdefghij"
  const ref = db.doc(other)
  await assertSucceeds(update(admin,other,{...edit,daXoa:true}))
  const payload = async()=>({action:"deleteDish",uid:"chef",ma:ref.id,ten:recipe.ten,
    version:(await read(admin,other)).data().updatedAt,createdAt:stamp})
  await assertSucceeds(send(admin,next(3),await payload()))
  await assertSucceeds(update(admin,other,{...edit,moTa:"updated"}))
  assert.equal((await execute(next(3))).result,"changed")
  await assertSucceeds(send(admin,next(4),await payload()))
  await db.doc("admins/chef").update({role:"user"})
  assert.equal((await execute(next(4))).result,"denied")
  assert.equal((await ref.get()).data().moTa,"updated")
})
