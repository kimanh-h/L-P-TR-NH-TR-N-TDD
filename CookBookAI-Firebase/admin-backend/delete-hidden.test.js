"use strict"
const test = require("node:test")
const assert = require("node:assert/strict")
const {Timestamp} = require("firebase-admin/firestore")
const {valid} = require("./delete-hidden")
const ma = "a".repeat(20)
const base = {uid:"chef",ma:"cloud_"+ma,ten:"Món ăn",version:Timestamp.now(),createdAt:Timestamp.now(),action:"deleteDish"}
for(const [name,fields,expected] of [
  ["hidden dish request",{},true],["invalid path",{uid:"bad/path"},false],["sample",{ma:"goi_muc"},false],
  ["category",{ma,action:"deleteCategory"},true],["built-in",{ma,action:"deleteCategory",ten:"Món Kho"},false],
  ["rename",{ma,action:"renameCategory",newName:"Món mới",moTa:""},true],
  ["QA reserved",{ma:"cloud_qIUZ13puUUs7cjaysecL"},false],["QA name",{ten:"QA-CookBook-R2"},false],
  ["invalid version",{version:"x"},false],["unknown",{action:"purge"},false]
]) test(name,()=>assert.equal(valid({...base,...fields}),expected))
