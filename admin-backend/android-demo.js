"use strict"
// Test fixture. Only the local Auth and Firestore emulators and a named Android emulator.
const {execFileSync,execFile} = require("node:child_process")
const {promisify} = require("node:util")
const assert = require("node:assert/strict")
const {initializeApp,deleteApp} = require("firebase-admin/app")
const {getAuth} = require("firebase-admin/auth")
const {getFirestore,FieldValue} = require("firebase-admin/firestore")

const {FIRESTORE_EMULATOR_HOST,FIREBASE_AUTH_EMULATOR_HOST,SPARK_ADB,SPARK_DEVICE} = process.env
assert.equal(FIRESTORE_EMULATOR_HOST,"127.0.0.1:8787")
assert.equal(FIREBASE_AUTH_EMULATOR_HOST,"127.0.0.1:9099")
assert.match(SPARK_DEVICE,/^emulator-\d+$/)
const bridge = ["-s",SPARK_DEVICE]
const sync = (...args)=>execFileSync(SPARK_ADB,[...bridge,...args],{encoding:"utf8",timeout:30000})
async function main(){
  const app = initializeApp({projectId:"demo-cookbook-test"})
  const db = getFirestore(app)
  const ma = "cloud_AndroidDemo123456789"
  const auth = getAuth(app)
  const mapped = []

  try {
    const user = await auth.createUser({email:"chef@example.com",password:"demo-android-pass"})
    await db.doc("admins/"+user.uid).set({role:"admin"})
    const dish = db.doc("mon_an/"+ma)
    await dish.create({ten:"Món Android",loai:"Món Gỏi",daXoa:true,updatedAt:FieldValue.serverTimestamp()})
    for(const port of ["tcp:8787","tcp:9099"]){
      sync("reverse","--no-rebind",port,port)
      mapped.push(port)
    }
    const cat = db.doc("the_loai/AndroidDemo123456789")
    await cat.create({ten:"Nhóm thử",moTa:"",updatedAt:FieldValue.serverTimestamp()})
    const keep = db.doc("mon_an/cloud_KeepAndroid123456789")
    await keep.create({ten:"Món giữ",loai:"Nhóm thử",loaiId:cat.id,daXoa:true,updatedAt:FieldValue.serverTimestamp(),
      moTa:"",anhUrl:"",nguyenLieu:["a"],cacBuoc:["b"],updatedBy:user.uid})
    const rating = db.doc("danh_gia_cong_thuc/"+keep.id+"/nguoi_dung/reviewer")
    await rating.set({diem:4})
    const {stdout} = await promisify(execFile)(SPARK_ADB,[...bridge,"shell","am","instrument","-w","-e","spark","demo-only","-e","class","com.example.cookbookai.SparkLocalTest","com.example.cookbookai.test/androidx.test.runner.AndroidJUnitRunner"],{timeout:90000})
    console.log(stdout)
    assert.ok(stdout.includes("OK (1 test)"),"Android instrumentation failed")
    assert.equal((await dish.get()).exists,false)
    assert.ok((await db.doc("mon_da_xoa/"+ma).get()).exists)
    assert.ok((await db.doc("loai_da_xoa/"+cat.id).get()).exists)
    assert.ok((await rating.get()).exists)
    assert.equal((await keep.get()).data().loai,"Món Xào")
    assert.equal((await db.collection("yeu_cau_spark").get()).size,0)
    console.log("Direct deletion verified, hidden dish and its rating retained. No operator request.")
  } finally {

    for(const port of mapped) sync("reverse","--remove",port)
    await deleteApp(app)
  }
}
main().catch(e=>{console.error(e);process.exitCode=1})
