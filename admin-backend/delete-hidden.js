"use strict"
const {isDeepStrictEqual} = require("node:util")
const {FieldValue,Timestamp} = require("firebase-admin/firestore")
const core = ["Món Gỏi","Món Kho","Món Chiên","Món Nướng","Món Canh","Món Xào"]
const reserved = new Set(["cloud_qIUZ13puUUs7cjaysecL","cloud_sBHFwPKcJ3kaWOc7Le8X",
  "cloud_tlqGGJfNzVSMbbcnkvtp","h9a62q1WEMIMCYeYkSnz"])
const auto = /^[a-zA-Z0-9]{20}$/
const project = "cookbookai-1cf04"
const text = (s,min,max)=>typeof s==="string" && s.length>=min && s.length<=max && s===s.trim()
function encode(x) {
  if (x instanceof Timestamp) return {timestamp:[x.seconds,x.nanoseconds]}
  if (x===null || ["string","boolean"].includes(typeof x) || Number.isSafeInteger(x)) return x
  if (Array.isArray(x)) return x.map(encode)
  if (x && Object.getPrototypeOf(x)===Object.prototype)
    return {fields:Object.fromEntries(Object.entries(x).map(([k,v])=>[k,encode(v)]))}
  throw Error("Kiểu dữ liệu chưa hỗ trợ, dừng xử lý.")
}
function valid(r) {
  if (!r || !text(r.uid,1,128) || r.uid.includes("/") || !text(r.ma,1,32) ||
      !text(r.ten,3,100) || !(r.version instanceof Timestamp) || !(r.createdAt instanceof Timestamp) ||
      reserved.has(r.ma) || /^QA-CookBook/.test(r.ten)) return false
  if (r.action==="deleteDish") return /^cloud_[a-zA-Z0-9]{20}$/.test(r.ma)
  if (!auto.test(r.ma) || core.includes(r.ten) || r.ten.length>60) return false
  return r.action==="deleteCategory" || (r.action==="renameCategory" && text(r.newName,3,60) &&
    !core.includes(r.newName) && r.newName!==r.ten && !/^QA-CookBook/.test(r.newName) && text(r.moTa,0,250))
}
async function checkLinks(db,tx,target,r) {
  if ((await target.listCollections()).length) return "linked"
  if (r.action==="deleteDish") {
    const root = db.doc("danh_gia_cong_thuc/"+r.ma)
    if ((await tx.get(db.doc("mon_da_xoa/"+r.ma))).exists) return "changed"
    if ((await tx.get(root)).exists || !(await tx.get(root.collection("nguoi_dung").limit(1))).empty ||
        (await root.listCollections()).some(group=>group.id!=="nguoi_dung")) return "linked"
  } else {
    // Include legacy documents with a name only, hidden recipes and ID-based links.
    const matching = await tx.get(db.collection("the_loai").where("ten","==",r.ten).limit(2))
    if (matching.size!==1 || matching.docs[0].id!==r.ma) return "linked"
    const queries = [["mon_an","loai",r.ten],["mon_an","loaiId",r.ma]]
    if (r.action==="renameCategory") {
      queries.push(["the_loai","ten",r.newName],["mon_an","loai",r.newName])
    }
    for (const [collection,key,value] of queries)
      if (!(await tx.get(db.collection(collection).where(key,"==",value).limit(1))).empty) return "linked"
  }
  return null
}
// Preview is read-only. Apply rechecks everything in a single transaction.
// Only the request ID passed separately on the command line selects a target.
async function processRequest(db,id,backup) {
  if (!auto.test(id) || ![project,"demo-cookbook-test"].includes(db.projectId)) throw Error("Sai mã hoặc dự án.")
  const ref = db.doc("yeu_cau_spark/"+id)
  return db.runTransaction(async tx=>{
    const snap = await tx.get(ref)
    const r = snap.data()
    if (!snap.exists || r.result) return {result:r?.result || "missing"}
    if (!valid(r)) return {result:"invalid"}
    const elapsed = snap.readTime.toMillis()-r.createdAt.toMillis()
    if (elapsed<0 || elapsed>15*60*1000) return {result:"expired"}
    const actor = await tx.get(db.doc("admins/"+r.uid))
    if (actor.get("role")!=="admin") return {result:"denied"}
    const dish = r.action==="deleteDish"
    const target = db.doc((dish?"mon_an/":"the_loai/")+r.ma)
    const before = await tx.get(target)
    if (!before.exists || before.get("ten")!==r.ten || !r.version.isEqual(before.get("updatedAt")) ||
        (dish && before.get("daXoa")!==true)) return {result:"changed"}
    const blocked = await checkLinks(db,tx,target,r)
    if (blocked) return {result:blocked}
    const snapshot = {project:db.projectId,database:"(default)",request:id,action:r.action,
      path:target.path,name:r.ten,newName:r.newName??null,requestData:encode(r),
      requestTime:encode(snap.updateTime),version:encode(before.updateTime),data:encode(before.data())}
    if (backup===undefined) return {result:"ready",snapshot}
    if (!isDeepStrictEqual(snapshot,backup)) throw Error("Dữ liệu khác bản sao, đã dừng.")
    const result = r.action==="renameCategory" ? "renamed" : "deleted"
    if (dish) tx.create(db.doc("mon_da_xoa/"+r.ma),{deletedAt:FieldValue.serverTimestamp()})
    if (result==="renamed")
      tx.update(target,{ten:r.newName,moTa:r.moTa,updatedAt:FieldValue.serverTimestamp()})
    else tx.delete(target,{lastUpdateTime:before.updateTime})
    tx.update(ref,{result,processedAt:FieldValue.serverTimestamp()})
    return {result}
  },{maxAttempts:1})
}
module.exports = {project,processRequest,valid}

