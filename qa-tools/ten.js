"use strict"
const { isDeepStrictEqual } = require("node:util")
const { Timestamp } = require("firebase-admin/firestore")

const PROJECT = "cookbookai-1cf04"
const R2 = "QA-CookBook-R2"
const PRIOR = "QA-CookBook-231226-1302"
const dishes = [
  ["cloud_qIUZ13puUUs7cjaysecL", R2, 1798007515, "Món Gỏi", null],
  ["cloud_sBHFwPKcJ3kaWOc7Le8X", R2+"-Admin", 1798007137, "Món Gỏi", R2],
  ["cloud_tlqGGJfNzVSMbbcnkvtp", PRIOR, 1798006450, PRIOR, PRIOR]
]
const category = "the_loai/h9a62q1WEMIMCYeYkSnz"
const records = [
  ["de_xuat_mon_an/MLciHkjL1PqDpuyYdJZT", "tenMon", R2, "Da duyet", 1798007470],
  ["de_xuat_mon_an/q6O1nmSdMIJm7iS0iE2Z", "tenMon", PRIOR, "Da duyet", 1798005797],
  ["phan_hoi/VJN4gSXotObB08hCm48Y", "noiDung", R2, "Da xu ly", 1798007485],
  ["phan_hoi/Ss7GUZuRIW6RyKGsQrPg", "noiDung", PRIOR, "Da xu ly", 1798005801]
]

function requireMatch(ok, reason) {
  if (!ok) throw new Error("Dừng đối chiếu QA. " + reason)
}

// Encode timestamps exactly, including nanoseconds. Reject unfamiliar field types.
function encode(v) {
  if (v instanceof Timestamp) return {timestamp:[v.seconds,v.nanoseconds]}
  if (v === null || ["string","boolean"].includes(typeof v) || Number.isSafeInteger(v)) return v
  if (Array.isArray(v)) return v.map(encode)
  if (v && Object.getPrototypeOf(v) === Object.prototype)
    return {fields:Object.fromEntries(Object.entries(v).map(([k,x])=>[k,encode(x)]))}
  throw new Error("Gặp kiểu dữ liệu không thuộc bộ QA.")
}

async function inspect(db,tx) {
  const targets = []
  async function one(path) {
    const snap = await tx.get(db.doc(path))
    requireMatch(snap.exists, "Thiếu " + path)
    targets.push(snap)
    return snap.data()
  }
  const authors = new Set()
  for (const [id,name,created,group,comment] of dishes) {
    const d = await one("mon_an/"+id)
    requireMatch(d.ten === name && d.loai === group && d.daXoa === true &&
      d.createdAt?.seconds === created && d.moTa?.startsWith(comment || name), id)
    const root = db.collection("danh_gia_cong_thuc").doc(id)
    requireMatch(!(await tx.get(root)).exists, "Có tài liệu tổng hợp đánh giá " + id)
    requireMatch((await root.listCollections()).every(c => c.id === "nguoi_dung"),
      "Phát hiện nhóm dữ liệu liên quan ngoài phạm vi " + id)
    const reviews = await tx.get(root.collection("nguoi_dung"))
    requireMatch(reviews.size === (comment ? 1 : 0), "Số đánh giá thay đổi " + id)
    if (comment) {
      const snap = reviews.docs[0], r = snap.data()
      requireMatch(snap.id.endsWith("51I82") && r.uid === snap.id && r.diem === 4 &&
        r.nhanXet === comment, "Đánh giá không khớp " + id)
      authors.add(snap.id)
      targets.push(snap)
    }
  }
  requireMatch(authors.size === 1, "Hai đánh giá không còn cùng tài khoản thử.")
  const c = await one(category)
  requireMatch(c.ten === PRIOR && c.moTa === "", "Thể loại không khớp")
  const group = await tx.get(db.collection("mon_an").where("loai","==",PRIOR))
  requireMatch(group.size === 1 && group.docs[0].id === dishes[2][0], "Thể loại còn món khác")
  const byId = await tx.get(db.collection("mon_an").where("loaiId","==",db.doc(category).id))
  requireMatch(byId.docs.every(doc=>doc.id===dishes[2][0]), "Thể loại có liên kết khác qua loaiId")
  for (const [path,key,name,state,created] of records) {
    const d = await one(path)
    requireMatch(d[key] === name && d.trangThai === state && d.createdAt?.seconds === created, path)
    if (key === "tenMon") requireMatch(d.lyDo === name+" kiểm thử đồng bộ", "Lý do đã đổi " + path)
    else requireMatch(d.sao === 4, "Số sao phản hồi đã đổi " + path)
  }
  requireMatch(targets.length === 10 && new Set(targets.map(s=>s.ref.path)).size === 10, "Không đủ 10 bản riêng biệt.")
  for (const d of targets) {
    requireMatch((await d.ref.listCollections()).length === 0, "Có dữ liệu con " + d.ref.path)
  }
  return targets
}

async function run(db, project, approvedSnapshot) {
  requireMatch(db.projectId === project && [PROJECT,"demo-cookbook-test"].includes(project), "Sai dự án")
  return db.runTransaction(async tx => {
    const targets = await inspect(db,tx)
    const snapshot = {
      project, database:"(default)", version:1,
      docs:targets.map(s=>({path:s.ref.path,version:encode(s.updateTime),data:encode(s.data())}))
    }
    if (approvedSnapshot !== undefined) {
      // No paths from an external file are used to choose what to delete.
      requireMatch(isDeepStrictEqual(snapshot,approvedSnapshot),"Dữ liệu khác bản sao. Không xóa.")
      for (const d of targets) tx.delete(d.ref, {lastUpdateTime:d.updateTime})
    }
    return snapshot
  }, {maxAttempts:1})
}

module.exports = {PROJECT,run}
