function initializeCoreMod() {
    var Opcodes = Java.type('org.objectweb.asm.Opcodes');
    var MethodInsnNode = Java.type('org.objectweb.asm.tree.MethodInsnNode');
    var InsnNode = Java.type('org.objectweb.asm.tree.InsnNode');

    var LOADER_OWNER = 'com/coint/recipes/CointMultiblockRecipes';
    var BUILDER_OWNER = 'com/gtolib/api/recipe/RecipeBuilder';

    return {
        'coint_recipe_data': {
            'target': {
                'type': 'CLASS',
                'name': 'com.gtocore.data.Data'
            },
            'transformer': function (classNode) {
                var method = null;
                for (var i = 0; i < classNode.methods.size(); i++) {
                    var candidate = classNode.methods.get(i);
                    if (candidate.name === 'commonInit' && candidate.desc === '()V') {
                        method = candidate;
                        break;
                    }
                }
                if (method === null) {
                    throw new Error('Required method not found: com.gtocore.data.Data#commonInit()V');
                }

                var initCall = null;
                var finishCall = null;
                for (var insn = method.instructions.getFirst(); insn !== null; insn = insn.getNext()) {
                    if (insn.getOpcode() !== Opcodes.INVOKESTATIC
                            || insn.owner !== BUILDER_OWNER) {
                        continue;
                    }
                    if (insn.name === 'initialization' && initCall === null) {
                        initCall = insn;
                    } else if (insn.name === 'finish' && finishCall === null) {
                        finishCall = insn;
                    }
                }
                if (initCall === null) {
                    throw new Error('RecipeBuilder.initialization() call not found in Data#commonInit()V');
                }
                if (finishCall === null) {
                    throw new Error('RecipeBuilder.finish() call not found in Data#commonInit()V');
                }

                // Load COINT recipes right after GTOCore opens the recipe session, so they
                // are treated exactly like the mod's own recipes (staging + index build).
                var reloadInsn = new MethodInsnNode(
                    Opcodes.INVOKESTATIC, LOADER_OWNER, 'reload', '()I', false);
                method.instructions.insert(initCall, reloadInsn);
                method.instructions.insert(reloadInsn, new InsnNode(Opcodes.POP));
                // Mark the index as baked and re-apply anything the bake dropped.
                method.instructions.insert(finishCall, new MethodInsnNode(
                    Opcodes.INVOKESTATIC, LOADER_OWNER, 'markBaked', '()V', false));

                print('[COINT] multiblock recipe loader hooked into Data#commonInit');
                return classNode;
            }
        }
    };
}
