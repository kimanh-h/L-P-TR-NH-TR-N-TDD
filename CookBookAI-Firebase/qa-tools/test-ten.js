"use strict"
const {Timestamp} = require("firebase-admin/firestore")
const {run} = require("./ten")
const assert = require("node:assert/strict")
const stamp = seconds=>new Timestamp(seconds, 0)
const old = "QA-CookBook-231226-1302", r2 = "QA-CookBook-R2"
const author = "demo51I82"
const g = "Món Gỏi"
const first = "mon_an/cloud_qIUZ13puUUs7cjaysecL"
const second = "mon_an/cloud_sBHFwPKcJ3kaWOc7Le8X"
const third = "mon_an/cloud_tlqGGJfNzVSMbbcnkvtp"
const item = (ten,loai,sec) => ({ten,moTa:ten+" mô phỏng",loai,createdAt:stamp(sec),daXoa:true})
const review = nhanXet => ({nhanXet,diem:4,uid:author})
const proposal = (tenMon,sec)=>({tenMon,trangThai:"Da duyet",lyDo:tenMon+" kiểm thử đồng bộ",createdAt:stamp(sec)})
const feedback = (noiDung,sec)=>({noiDung,trangThai:"Da xu ly",createdAt:stamp(sec),sao:4})
module.exports = async function testTen(db) {
  assert.equal(db.projectId,"demo-cookbook-test")
  const entries = [
    [first,item(r2,g,1798007515)],
    [second,item(r2+"-Admin",g,1798007137)],
    [third,item(old,old,1798006450)],
    ["danh_gia_cong_thuc/cloud_sBHFwPKcJ3kaWOc7Le8X/nguoi_dung/"+author,review(r2)],
    ["danh_gia_cong_thuc/cloud_tlqGGJfNzVSMbbcnkvtp/nguoi_dung/"+author,review(old)],
    ["the_loai/h9a62q1WEMIMCYeYkSnz",{ten:old,moTa:""}],
    ["de_xuat_mon_an/MLciHkjL1PqDpuyYdJZT",proposal(r2,1798007470)],
    ["de_xuat_mon_an/q6O1nmSdMIJm7iS0iE2Z",proposal(old,1798005797)],
    ["phan_hoi/VJN4gSXotObB08hCm48Y",feedback(r2,1798007485)],
    ["phan_hoi/Ss7GUZuRIW6RyKGsQrPg",feedback(old,1798005801)]
  ]
  const keep = db.doc("mon_an/not-a-test")
  const batch = db.batch()
  for (const [path,data] of entries) batch.set(db.doc(path),data)
  batch.set(keep,{ten:r2,loai:g})
  await batch.commit()
  const count = async()=> (await db.getAll(...entries.map(([path])=>db.doc(path)))).filter(s=>s.exists).length
  const preview = async()=>JSON.parse(JSON.stringify(await run(db,db.projectId)))
  const original = await preview()
  assert.equal(await count(),10)
  const fake = structuredClone(original)
  fake.docs[0].path=keep.path
  await assert.rejects(run(db,db.projectId,fake),/Dữ liệu khác/)
  await keep.update({loai:old})
  await assert.rejects(run(db,db.projectId,original),/Thể loại còn món khác/)
  await keep.update({loai:g})
  await keep.set({ten:r2,loai:g,loaiId:"h9a62q1WEMIMCYeYkSnz"})
  await assert.rejects(run(db,db.projectId,original),/loaiId/)
  await keep.set({ten:r2,loai:g})
  const extra = db.doc("danh_gia_cong_thuc/cloud_qIUZ13puUUs7cjaysecL/nguoi_dung/extra")
  await extra.set({diem:5})
  await assert.rejects(run(db,db.projectId,original),/Số đánh giá thay đổi/)
  await extra.delete()
  await db.doc(first).update({daXoa:false})
  await assert.rejects(run(db,db.projectId,original),/Dừng đối chiếu/)
  await db.doc(first).update({daXoa:true})
  await assert.rejects(run(db,db.projectId,original),/Dữ liệu khác/)
  assert.equal(await count(),10)
  const fresh = await preview()
  await run(db,db.projectId,fresh)
  assert.equal(await count(),0)
  assert.deepEqual((await keep.get()).data(),{ten:r2,loai:g})
  await assert.rejects(run(db,db.projectId,fresh),/Thiếu/)
}
